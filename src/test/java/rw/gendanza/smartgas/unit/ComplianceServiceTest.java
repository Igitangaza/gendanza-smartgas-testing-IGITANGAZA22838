package rw.gendanza.smartgas.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import rw.gendanza.smartgas.model.Cylinder;
import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.CylinderStatus;
import rw.gendanza.smartgas.repository.InMemoryCylinderRepository;
import rw.gendanza.smartgas.service.ComplianceService;

/** Unit tests for FR-05 ComplianceService: one test per SFR (UT-05.1 .. UT-05.3). */
@DisplayName("FR-05 ComplianceService - unit tests")
class ComplianceServiceTest {
    private InMemoryCylinderRepository cylinders;
    private ComplianceService service;

    @BeforeEach
    void setUp() {
        cylinders = new InMemoryCylinderRepository();
        service = new ComplianceService(cylinders);
    }

    /** A normal date and the special leap-day case. */
    @ParameterizedTest(name = "inspected {0} -> next {1}")
    @CsvSource({"2025-11-10, 2026-11-10", "2024-02-29, 2025-02-28"})
    @DisplayName("UT-05.1 nextInspectionDate = last inspection + 12 months")
    void nextInspectionDate(LocalDate last, LocalDate expectedNext) {
        assertEquals(expectedNext, service.nextInspectionDate(cylinder("GZ-000001", last)));
    }

    /** Boundary around the due date 10/11/2026: one day before, the day itself, one day after. */
    @ParameterizedTest(name = "today {0} -> overdue {1}")
    @CsvSource({"2026-11-09, false", "2026-11-10, false", "2026-11-11, true"})
    @DisplayName("UT-05.2 isOverdue only when today is after the due date")
    void isOverdue(LocalDate today, boolean expected) {
        assertEquals(expected, service.isOverdue(cylinder("GZ-000001", LocalDate.of(2025, 11, 10)), today));
    }

    @Test
    @DisplayName("UT-05.3 blockOverdue blocks overdue cylinders in the depot and leaves the others")
    void blockOverdue() {
        LocalDate today = LocalDate.of(2026, 11, 10);
        Cylinder overdue = save(cylinder("GZ-000001", today.minusMonths(13)));
        Cylinder fresh = save(cylinder("GZ-000002", today.minusMonths(2)));
        Cylinder overdueReserved = save(cylinder("GZ-000003", today.minusMonths(14)));
        overdueReserved.setStatus(CylinderStatus.RESERVED);

        assertEquals(List.of("GZ-000001"), service.blockOverdue(today));
        assertEquals(CylinderStatus.BLOCKED, overdue.getStatus());
        assertEquals(CylinderStatus.AVAILABLE, fresh.getStatus());
        assertEquals(CylinderStatus.RESERVED, overdueReserved.getStatus());
    }

    private Cylinder save(Cylinder cylinder) {
        cylinders.save(cylinder);
        return cylinder;
    }

    private static Cylinder cylinder(String serial, LocalDate lastInspection) {
        return new Cylinder(serial, CylinderSize.KG12, lastInspection);
    }
}
