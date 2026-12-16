package rw.gendanza.smartgas.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import rw.gendanza.smartgas.model.Cylinder;
import rw.gendanza.smartgas.model.CylinderStatus;
import rw.gendanza.smartgas.repository.CylinderRepository;

/** FR-05 Safety Compliance: inspections every 12 months; block unsafe cylinders. Tested by IT-05. */
public class ComplianceService {
    static final int INSPECTION_INTERVAL_MONTHS = 12;

    private final CylinderRepository cylinders;

    public ComplianceService(CylinderRepository cylinders) {
        this.cylinders = cylinders;
    }

    /** SFR-05.1 (UT-05.1): next inspection = last inspection + 12 months. */
    public LocalDate nextInspectionDate(Cylinder cylinder) {
        if (cylinder == null) {
            throw new IllegalArgumentException("Cylinder is required");
        }
        return cylinder.getLastInspection().plusMonths(INSPECTION_INTERVAL_MONTHS);
    }

    /** SFR-05.2 (UT-05.2): overdue only when today is AFTER the due date (the due date itself is fine). */
    public boolean isOverdue(Cylinder cylinder, LocalDate today) {
        if (today == null) {
            throw new IllegalArgumentException("Today's date is required");
        }
        return today.isAfter(nextInspectionDate(cylinder));
    }

    /** SFR-05.3 (UT-05.3): block every overdue cylinder still in the depot. Returns the blocked serials. */
    public List<String> blockOverdue(LocalDate today) {
        List<String> blocked = new ArrayList<>();
        for (Cylinder cylinder : cylinders.findAll()) {
            if (cylinder.getStatus() == CylinderStatus.AVAILABLE && isOverdue(cylinder, today)) {
                cylinder.setStatus(CylinderStatus.BLOCKED);
                cylinders.save(cylinder);
                blocked.add(cylinder.getSerial());
            }
        }
        return blocked;
    }

    /** Records a new inspection; a BLOCKED cylinder that passes goes back to AVAILABLE. */
    public Cylinder recordInspection(String serial, LocalDate inspectionDate) {
        Cylinder cylinder = cylinders.findBySerial(serial)
                .orElseThrow(() -> new IllegalArgumentException("Cylinder " + serial + " not found"));
        if (inspectionDate == null || inspectionDate.isBefore(cylinder.getLastInspection())) {
            throw new IllegalArgumentException("Inspection date cannot be before the last inspection");
        }
        cylinder.setLastInspection(inspectionDate);
        if (cylinder.getStatus() == CylinderStatus.BLOCKED) {
            cylinder.setStatus(CylinderStatus.AVAILABLE);
        }
        cylinders.save(cylinder);
        return cylinder;
    }
}
