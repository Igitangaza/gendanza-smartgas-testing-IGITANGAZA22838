package rw.gendanza.smartgas.model;

/** Life cycle of one physical cylinder in the depot. */
public enum CylinderStatus {
    /** In the depot and can be sold. */
    AVAILABLE,
    /** Reserved for a placed order. */
    RESERVED,
    /** Delivered to a customer. */
    SOLD,
    /** Inspection overdue - must not be reserved or sold (SAF-01). */
    BLOCKED
}
