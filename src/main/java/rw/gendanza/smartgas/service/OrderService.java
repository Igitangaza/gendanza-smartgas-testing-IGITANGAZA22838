package rw.gendanza.smartgas.service;

import java.time.LocalDate;
import java.util.List;

import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.Order;
import rw.gendanza.smartgas.model.OrderStatus;
import rw.gendanza.smartgas.model.Payment;
import rw.gendanza.smartgas.model.PaymentMethod;
import rw.gendanza.smartgas.repository.CustomerRepository;
import rw.gendanza.smartgas.repository.OrderRepository;

/** FR-02 Order Management: place, track and cancel orders. Tested by IT-02. */
public class OrderService {
    static final int QTY_MIN = 1;
    static final int QTY_MAX = 50;

    private final OrderRepository orders;
    private final CustomerRepository customers;
    private final InventoryService inventory;
    private final BillingService billing;

    public OrderService(OrderRepository orders, CustomerRepository customers,
                        InventoryService inventory, BillingService billing) {
        this.orders = orders;
        this.customers = customers;
        this.inventory = inventory;
        this.billing = billing;
    }

    /** SFR-02.1 (UT-02.1): size must be 6, 12 or 15 kg and quantity 1-50. */
    public boolean validateOrder(int sizeKg, int quantity) {
        boolean validSize = sizeKg == 6 || sizeKg == 12 || sizeKg == 15;
        return validSize && quantity >= QTY_MIN && quantity <= QTY_MAX;
    }

    /**
     * SFR-02.2 (UT-02.2): reserve stock, set the total and save the order as PENDING.
     * SAF-02: every check happens before anything is saved, so a failed order reserves no stock.
     */
    public Order placeOrder(String customerId, int sizeKg, int quantity, LocalDate orderDate) {
        if (!validateOrder(sizeKg, quantity)) {
            throw new IllegalArgumentException("Size must be 6, 12 or 15 kg and quantity 1-50");
        }
        if (orderDate == null) {
            throw new IllegalArgumentException("Order date is required");
        }
        if (customers.findById(customerId).isEmpty()) {
            throw new IllegalArgumentException("Customer " + customerId + " not found");
        }
        CylinderSize size = CylinderSize.fromKg(sizeKg);
        long total = billing.calculateTotal(size, quantity);
        List<String> serials = inventory.reserve(size, quantity, orderDate);
        String id = String.format("ORD-%04d", orders.count() + 1);
        Order order = new Order(id, customerId, size, quantity, total, orderDate, serials);
        orders.save(order);
        return order;
    }

    /**
     * SFR-02.3 (UT-02.3): only allowed status changes. Cancelling goes through cancelOrder so stock is released;
     * delivering marks the order's cylinders as sold.
     */
    public Order changeStatus(String orderId, OrderStatus newStatus) {
        if (newStatus == OrderStatus.CANCELLED) {
            return cancelOrder(orderId);
        }
        Order order = findOrder(orderId);
        order.moveTo(newStatus);
        if (newStatus == OrderStatus.DELIVERED) {
            inventory.markSold(order.getCylinderSerials());
        }
        orders.save(order);
        return order;
    }

    /** SFR-02.4 (UT-02.4): cancel only PENDING or CONFIRMED orders and put their cylinders back in stock. */
    public Order cancelOrder(String orderId) {
        Order order = findOrder(orderId);
        if (order.getStatus() != OrderStatus.PENDING && order.getStatus() != OrderStatus.CONFIRMED) {
            throw new IllegalStateException("Only PENDING or CONFIRMED orders can be cancelled; "
                    + orderId + " is " + order.getStatus());
        }
        inventory.release(order.getCylinderSerials());
        order.moveTo(OrderStatus.CANCELLED);
        orders.save(order);
        return order;
    }

    /** Pays an order through BillingService (menu option 3). */
    public Payment pay(String orderId, PaymentMethod method, String phone) {
        Order order = findOrder(orderId);
        Payment payment = billing.processPayment(order, method, phone);
        orders.save(order);
        return payment;
    }

    public Order findOrder(String orderId) {
        return orders.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order " + orderId + " not found"));
    }
}
