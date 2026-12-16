package rw.gendanza.smartgas.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** A customer order for one cylinder size. Money is long RWF (NFR-02). */
public class Order {
    private final String id;
    private final String customerId;
    private final CylinderSize size;
    private final int quantity;
    private final long totalRwf;
    private final LocalDate orderDate;
    private final List<String> cylinderSerials;
    private OrderStatus status;
    private Payment payment;

    public Order(String id, String customerId, CylinderSize size, int quantity, long totalRwf,
                 LocalDate orderDate, List<String> cylinderSerials) {
        this.id = id;
        this.customerId = customerId;
        this.size = size;
        this.quantity = quantity;
        this.totalRwf = totalRwf;
        this.orderDate = orderDate;
        this.cylinderSerials = new ArrayList<>(cylinderSerials);
        this.status = OrderStatus.PENDING;
    }

    /** Moves the order to a new status, enforcing the allowed changes (SFR-02.3). */
    public void moveTo(OrderStatus next) {
        if (!status.canMoveTo(next)) {
            throw new IllegalStateException("Order " + id + " cannot go from " + status + " to " + next);
        }
        this.status = next;
    }

    /**
     * Puts back the status an order had when it was saved. Used only when an order is read from the
     * database; normal changes must go through moveTo() so the SFR-02.3 rules are enforced.
     */
    public void restoreStatus(OrderStatus saved) {
        this.status = Objects.requireNonNull(saved, "status");
    }

    public String getId() {
        return id;
    }

    public String getCustomerId() {
        return customerId;
    }

    public CylinderSize getSize() {
        return size;
    }

    public int getQuantity() {
        return quantity;
    }

    public long getTotalRwf() {
        return totalRwf;
    }

    public LocalDate getOrderDate() {
        return orderDate;
    }

    public List<String> getCylinderSerials() {
        return Collections.unmodifiableList(cylinderSerials);
    }

    public OrderStatus getStatus() {
        return status;
    }

    public Payment getPayment() {
        return payment;
    }

    public void setPayment(Payment payment) {
        this.payment = Objects.requireNonNull(payment, "payment");
    }

    public boolean isPaid() {
        return payment != null;
    }

    @Override
    public String toString() {
        return id + " " + customerId + " " + quantity + " x " + size + " = " + totalRwf + " RWF [" + status + "]";
    }
}
