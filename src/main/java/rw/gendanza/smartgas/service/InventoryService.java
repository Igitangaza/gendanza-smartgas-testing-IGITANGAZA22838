package rw.gendanza.smartgas.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import rw.gendanza.smartgas.model.Cylinder;
import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.CylinderStatus;
import rw.gendanza.smartgas.repository.CylinderRepository;

/** FR-03 Inventory Tracking: track stock per size and alert when low. Tested by IT-03. */
public class InventoryService {
    static final int LOW_STOCK_LIMIT = 20;
    static final int RESTOCK_MIN = 1;
    static final int RESTOCK_MAX = 500;

    private final CylinderRepository cylinders;
    private final ComplianceService compliance;

    public InventoryService(CylinderRepository cylinders, ComplianceService compliance) {
        this.cylinders = cylinders;
        this.compliance = compliance;
    }

    /** SFR-03.1 (UT-03.1): cylinders of this size that can be sold today (AVAILABLE and not overdue - SAF-01). */
    public int availableStock(CylinderSize size, LocalDate today) {
        return sellable(size, today).size();
    }

    /** SFR-03.2 (UT-03.2): reserve cylinders for an order; refuse (and reserve nothing) if there are not enough. */
    public List<String> reserve(CylinderSize size, int quantity, LocalDate today) {
        if (quantity < 1) {
            throw new IllegalArgumentException("Quantity to reserve must be at least 1");
        }
        List<Cylinder> sellable = sellable(size, today);
        if (sellable.size() < quantity) {
            throw new IllegalStateException("Not enough " + size + " stock: requested " + quantity
                    + ", available " + sellable.size());
        }
        List<String> serials = new ArrayList<>();
        for (Cylinder cylinder : sellable.subList(0, quantity)) {
            cylinder.setStatus(CylinderStatus.RESERVED);
            cylinders.save(cylinder);
            serials.add(cylinder.getSerial());
        }
        return serials;
    }

    /** SFR-03.3 (UT-03.3): add 1-500 newly inspected cylinders. Returns the new serials. */
    public List<String> restock(CylinderSize size, int quantity, LocalDate inspectionDate) {
        if (size == null || inspectionDate == null) {
            throw new IllegalArgumentException("Size and inspection date are required");
        }
        if (quantity < RESTOCK_MIN || quantity > RESTOCK_MAX) {
            throw new IllegalArgumentException("Restock quantity must be 1-500, got " + quantity);
        }
        List<String> serials = new ArrayList<>();
        for (int i = 0; i < quantity; i++) {
            String serial = String.format("GZ-%06d", cylinders.count() + 1);
            cylinders.save(new Cylinder(serial, size, inspectionDate));
            serials.add(serial);
        }
        return serials;
    }

    /** SFR-03.4 (UT-03.4): low-stock alert when available stock is below 20. */
    public boolean isLowStock(CylinderSize size, LocalDate today) {
        return availableStock(size, today) < LOW_STOCK_LIMIT;
    }

    /** Puts reserved cylinders back on the shelf (used when an order is cancelled). */
    public void release(List<String> serials) {
        changeReserved(serials, CylinderStatus.AVAILABLE);
    }

    /** Marks reserved cylinders as sold (used when an order is delivered). */
    public void markSold(List<String> serials) {
        changeReserved(serials, CylinderStatus.SOLD);
    }

    private void changeReserved(List<String> serials, CylinderStatus newStatus) {
        for (String serial : serials) {
            cylinders.findBySerial(serial)
                    .filter(c -> c.getStatus() == CylinderStatus.RESERVED)
                    .ifPresent(c -> {
                        c.setStatus(newStatus);
                        cylinders.save(c);
                    });
        }
    }

    private List<Cylinder> sellable(CylinderSize size, LocalDate today) {
        if (size == null || today == null) {
            throw new IllegalArgumentException("Size and today's date are required");
        }
        return cylinders.findBySize(size).stream()
                .filter(c -> c.getStatus() == CylinderStatus.AVAILABLE)
                .filter(c -> !compliance.isOverdue(c, today))
                .toList();
    }
}
