package rw.gendanza.smartgas.model;

/**
 * LPG cylinder sizes sold by GENDANZA (Business Rule: 6/12/15 kg at 9,000/17,000/21,000 RWF).
 * Prices are placeholders (SRS Appendix C).
 */
public enum CylinderSize {
    KG6(6, 9_000L),
    KG12(12, 17_000L),
    KG15(15, 21_000L);

    private final int kg;
    private final long unitPriceRwf;

    CylinderSize(int kg, long unitPriceRwf) {
        this.kg = kg;
        this.unitPriceRwf = unitPriceRwf;
    }

    public int kg() {
        return kg;
    }

    public long unitPriceRwf() {
        return unitPriceRwf;
    }

    /** Returns the size for 6, 12 or 15 kg; throws IllegalArgumentException for anything else. */
    public static CylinderSize fromKg(int kg) {
        for (CylinderSize size : values()) {
            if (size.kg == kg) {
                return size;
            }
        }
        throw new IllegalArgumentException("Cylinder size must be 6, 12 or 15 kg, got " + kg);
    }

    @Override
    public String toString() {
        return kg + " kg";
    }
}
