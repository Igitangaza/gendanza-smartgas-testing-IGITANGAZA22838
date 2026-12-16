package rw.gendanza.smartgas.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.Order;
import rw.gendanza.smartgas.model.OrderStatus;
import rw.gendanza.smartgas.model.PaymentMethod;

/** IT-02 (FR-02 Order Management): OrderService with the real InventoryService and BillingService. */
class OrderManagementIntegrationTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 10);

    @Test
    @DisplayName("IT-02 place -> pay -> cancel moves the stock 30 -> 20 -> 30; a failed order reserves nothing; placing takes < 300 ms")
    void orderLifecycle() {
        SmartGasSystem sys = new SmartGasSystem();
        sys.inventory.restock(CylinderSize.KG12, 30, TODAY.minusMonths(1));
        String customerId = sys.customers.register("Eddy", "0781234567", 3).getId();

        Order order = assertTimeoutPreemptively(Duration.ofMillis(300),                  // NFR-01
                () -> sys.orders.placeOrder(customerId, 12, 10, TODAY));
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(161_500, order.getTotalRwf());                                       // 170,000 - 5%, free delivery
        assertEquals(20, sys.inventory.availableStock(CylinderSize.KG12, TODAY));

        assertThrows(IllegalStateException.class, () -> sys.orders.placeOrder(customerId, 12, 21, TODAY)); // SAF-02
        assertEquals(20, sys.inventory.availableStock(CylinderSize.KG12, TODAY));

        sys.orders.pay(order.getId(), PaymentMethod.CASH, null);
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());

        sys.orders.cancelOrder(order.getId());
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(30, sys.inventory.availableStock(CylinderSize.KG12, TODAY));
        assertEquals(1, sys.orderRepo.count());
    }
}
