package rw.gendanza.smartgas.model;

import java.time.LocalDate;
import java.util.Objects;

/** One physical LPG cylinder, identified by a serial such as GZ-000001. */
public class Cylinder {
    private final String serial;
    private final CylinderSize size;
    private LocalDate lastInspection;
    private CylinderStatus status;

    public Cylinder(String serial, CylinderSize size, LocalDate lastInspection) {
        this.serial = Objects.requireNonNull(serial, "serial");
        this.size = Objects.requireNonNull(size, "size");
        this.lastInspection = Objects.requireNonNull(lastInspection, "lastInspection");
        this.status = CylinderStatus.AVAILABLE;
    }

    public String getSerial() {
        return serial;
    }

    public CylinderSize getSize() {
        return size;
    }

    public LocalDate getLastInspection() {
        return lastInspection;
    }

    public void setLastInspection(LocalDate lastInspection) {
        this.lastInspection = Objects.requireNonNull(lastInspection, "lastInspection");
    }

    public CylinderStatus getStatus() {
        return status;
    }

    public void setStatus(CylinderStatus status) {
        this.status = Objects.requireNonNull(status, "status");
    }

    @Override
    public String toString() {
        return serial + " (" + size + ", " + status + ")";
    }
}
