package rw.gendanza.smartgas.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.Order;

/** IT-03 (FR-03 Inventory Tracking): InventoryService with OrderService and ComplianceService. */
class InventoryTrackingIntegrationTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 10);

    @Test
    @DisplayName("IT-03 orders lower the stock, the low-stock alert fires below 20 and clears after restock")
    void stockFollowsOrders() {
        SmartGasSystem sys = new SmartGasSystem();
        String customerId = sys.customers.register("Eddy", "0781234567", 3).getId();
        sys.inventory.restock(CylinderSize.KG6, 25, TODAY.minusMonths(1));
        sys.inventory.restock(CylinderSize.KG6, 4, TODAY.minusMonths(14));   // overdue - must not count (SAF-01)

        assertEquals(25, sys.inventory.availableStock(CylinderSize.KG6, TODAY));
        assertFalse(sys.inventory.isLowStock(CylinderSize.KG6, TODAY));

        Order order = sys.orders.placeOrder(customerId, 6, 6, TODAY);
        assertEquals(19, sys.inventory.availableStock(CylinderSize.KG6, TODAY));
        assertTrue(sys.inventory.isLowStock(CylinderSize.KG6, TODAY));

        sys.orders.cancelOrder(order.getId());
        assertFalse(sys.inventory.isLowStock(CylinderSize.KG6, TODAY));

        sys.orders.placeOrder(customerId, 6, 25, TODAY);                        // takes every good cylinder
        assertThrows(IllegalStateException.class, () -> sys.orders.placeOrder(customerId, 6, 1, TODAY));
        sys.inventory.restock(CylinderSize.KG6, 20, TODAY);
        assertEquals(20, sys.inventory.availableStock(CylinderSize.KG6, TODAY));
        assertFalse(sys.inventory.isLowStock(CylinderSize.KG6, TODAY));
        assertThrows(IllegalArgumentException.class, () -> sys.inventory.restock(CylinderSize.KG6, 501, TODAY));
    }
}
