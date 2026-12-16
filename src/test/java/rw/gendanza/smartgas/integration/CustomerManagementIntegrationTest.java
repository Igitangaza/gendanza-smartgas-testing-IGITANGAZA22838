package rw.gendanza.smartgas.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import rw.gendanza.smartgas.model.Customer;
import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.Order;
import rw.gendanza.smartgas.model.OrderStatus;
import rw.gendanza.smartgas.model.PaymentMethod;

/** IT-01 (FR-01 Customer Management): CustomerService working with OrderService, Inventory and Billing. */
class CustomerManagementIntegrationTest {

    @Test
    @DisplayName("IT-01 register customers, place and pay orders, and read each customer's purchase history")
    void customerLifecycle() {
        SmartGasSystem sys = new SmartGasSystem();
        sys.inventory.restock(CylinderSize.KG12, 30, LocalDate.of(2026, 10, 1));

        Customer eddy = sys.customers.register("Eddy Samuel", "0781234567", 4.0);
        Customer aline = sys.customers.register("Aline", "0721234567", 2.5);
        assertThrows(IllegalStateException.class, () -> sys.customers.register("Copy", "0781234567", 1));

        Order second = sys.orders.placeOrder(eddy.getId(), 12, 2, LocalDate.of(2026, 11, 10));
        Order first = sys.orders.placeOrder(eddy.getId(), 12, 1, LocalDate.of(2026, 11, 3));
        sys.orders.placeOrder(aline.getId(), 12, 3, LocalDate.of(2026, 11, 5));
        sys.orders.pay(first.getId(), PaymentMethod.CASH, null);

        List<Order> history = sys.customers.getPurchaseHistory(eddy.getId());

        assertEquals(List.of(first.getId(), second.getId()), history.stream().map(Order::getId).toList());
        assertEquals(OrderStatus.CONFIRMED, history.get(0).getStatus());
        assertEquals(18_000, history.get(0).getTotalRwf());     // 17,000 + 1,000 delivery
        assertEquals(OrderStatus.PENDING, history.get(1).getStatus());
        assertEquals(1, sys.customers.getPurchaseHistory(aline.getId()).size());
        assertTrue(sys.customers.allCustomers().containsAll(List.of(eddy, aline)));
    }
}
