package rw.gendanza.smartgas.model;

/** A registered GENDANZA customer. distanceKm is the distance from the depot (used for routes). */
public class Customer {
    private final String id;
    private final String name;
    private final String phone;
    private final double distanceKm;

    public Customer(String id, String name, String phone, double distanceKm) {
        this.id = id;
        this.name = name;
        this.phone = phone;
        this.distanceKm = distanceKm;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    @Override
    public String toString() {
        return id + " " + name + " (" + phone + ")";
    }
}
