package rw.gendanza.smartgas.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.CylinderStatus;
import rw.gendanza.smartgas.repository.InMemoryCylinderRepository;
import rw.gendanza.smartgas.service.ComplianceService;
import rw.gendanza.smartgas.service.InventoryService;

/** Unit tests for FR-03 InventoryService: one test per SFR (UT-03.1 .. UT-03.4). */
@DisplayName("FR-03 InventoryService - unit tests")
class InventoryServiceTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 10);
    private static final LocalDate FRESH = TODAY.minusMonths(1);     // inspected last month
    private static final LocalDate OVERDUE = TODAY.minusMonths(13);  // inspection overdue

    private InMemoryCylinderRepository cylinders;
    private InventoryService service;

    @BeforeEach
    void setUp() {
        cylinders = new InMemoryCylinderRepository();
        service = new InventoryService(cylinders, new ComplianceService(cylinders));
    }

    @Test
    @DisplayName("UT-03.1 availableStock counts only sellable cylinders of that size (SAF-01)")
    void availableStock() {
        List<String> serials = service.restock(CylinderSize.KG6, 5, FRESH);
        service.restock(CylinderSize.KG6, 2, OVERDUE);                         // overdue: not counted
        service.restock(CylinderSize.KG12, 3, FRESH);                          // other size: not counted
        cylinders.findBySerial(serials.get(0)).orElseThrow().setStatus(CylinderStatus.RESERVED);
        cylinders.findBySerial(serials.get(1)).orElseThrow().setStatus(CylinderStatus.BLOCKED);

        assertEquals(3, service.availableStock(CylinderSize.KG6, TODAY));
        assertEquals(0, service.availableStock(CylinderSize.KG15, TODAY));
        assertThrows(IllegalArgumentException.class, () -> service.availableStock(null, TODAY));
    }

    @Test
    @DisplayName("UT-03.2 reserve takes exactly the available stock, refuses one more and skips overdue cylinders")
    void reserve() {
        service.restock(CylinderSize.KG12, 2, OVERDUE);   // GZ-000001, GZ-000002
        service.restock(CylinderSize.KG12, 3, FRESH);     // GZ-000003 .. GZ-000005

        assertThrows(IllegalStateException.class, () -> service.reserve(CylinderSize.KG12, 4, TODAY));
        assertEquals(3, service.availableStock(CylinderSize.KG12, TODAY));     // nothing reserved

        List<String> reserved = service.reserve(CylinderSize.KG12, 3, TODAY);
        assertEquals(List.of("GZ-000003", "GZ-000004", "GZ-000005"), reserved);
        assertEquals(CylinderStatus.RESERVED, cylinders.findBySerial("GZ-000003").orElseThrow().getStatus());
        assertThrows(IllegalArgumentException.class, () -> service.reserve(CylinderSize.KG12, 0, TODAY));
    }

    /** Boundary values 0/1/500/501. */
    @ParameterizedTest(name = "restock {0} -> accepted = {1}")
    @CsvSource({"0, false", "1, true", "500, true", "501, false"})
    @DisplayName("UT-03.3 restock accepts 1-500 cylinders at a time")
    void restock(int quantity, boolean accepted) {
        if (accepted) {
            assertEquals(quantity, service.restock(CylinderSize.KG6, quantity, FRESH).size());
            assertEquals(quantity, service.availableStock(CylinderSize.KG6, TODAY));
        } else {
            assertThrows(IllegalArgumentException.class, () -> service.restock(CylinderSize.KG6, quantity, FRESH));
            assertEquals(0, cylinders.count());
        }
    }

    /** Boundary values around the limit of 20. */
    @ParameterizedTest(name = "{0} in stock -> low = {1}")
    @CsvSource({"19, true", "20, false", "21, false"})
    @DisplayName("UT-03.4 isLowStock alerts when stock is below 20")
    void isLowStock(int stock, boolean expectedLow) {
        service.restock(CylinderSize.KG12, stock, FRESH);
        assertEquals(expectedLow, service.isLowStock(CylinderSize.KG12, TODAY));
    }
}
