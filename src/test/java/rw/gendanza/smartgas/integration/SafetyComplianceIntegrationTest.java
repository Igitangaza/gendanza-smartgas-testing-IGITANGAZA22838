package rw.gendanza.smartgas.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.CylinderStatus;
import rw.gendanza.smartgas.model.Order;

/** IT-05 (FR-05 Safety Compliance): ComplianceService with InventoryService and OrderService (SAF-01). */
class SafetyComplianceIntegrationTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 10);

    @Test
    @DisplayName("IT-05 overdue cylinders are blocked, never sold, and come back after a new inspection")
    void overdueCylindersAreNeverSold() {
        SmartGasSystem sys = new SmartGasSystem();
        String customerId = sys.customers.register("Eddy", "0781234567", 2).getId();
        List<String> old = sys.inventory.restock(CylinderSize.KG15, 4, TODAY.minusMonths(13));
        sys.inventory.restock(CylinderSize.KG15, 2, TODAY.minusMonths(3));

        assertEquals(2, sys.inventory.availableStock(CylinderSize.KG15, TODAY));
        assertEquals(old, sys.compliance.blockOverdue(TODAY));
        old.forEach(s -> assertEquals(CylinderStatus.BLOCKED, sys.cylinderRepo.findBySerial(s).orElseThrow().getStatus()));

        assertThrows(IllegalStateException.class, () -> sys.orders.placeOrder(customerId, 15, 3, TODAY));
        assertEquals(2, sys.inventory.availableStock(CylinderSize.KG15, TODAY));   // nothing reserved (SAF-02)

        sys.compliance.recordInspection(old.get(0), TODAY);
        Order order = sys.orders.placeOrder(customerId, 15, 3, TODAY);

        assertEquals(3, order.getCylinderSerials().size());
        order.getCylinderSerials().forEach(s -> assertEquals(false, old.subList(1, 4).contains(s)));
    }
}
