package rw.gendanza.smartgas.service;

import java.util.Comparator;
import java.util.List;

import rw.gendanza.smartgas.model.Customer;
import rw.gendanza.smartgas.model.Order;
import rw.gendanza.smartgas.repository.CustomerRepository;
import rw.gendanza.smartgas.repository.OrderRepository;

/** FR-01 Customer Management: register customers and keep their purchase history. Tested by IT-01. */
public class CustomerService {
    static final int NAME_MIN = 2;
    static final int NAME_MAX = 50;
    private static final String NAME_PATTERN = "[A-Za-z]+( [A-Za-z]+)*";
    private static final String PHONE_PATTERN = "07[8923]\\d{7}";

    private final CustomerRepository customers;
    private final OrderRepository orders;

    public CustomerService(CustomerRepository customers, OrderRepository orders) {
        this.customers = customers;
        this.orders = orders;
    }

    /** SFR-01.1 (UT-01.1): a name of 2-50 letters (single spaces allowed between words). */
    public boolean validateName(String name) {
        if (name == null) {
            return false;
        }
        String trimmed = name.trim();
        return trimmed.length() >= NAME_MIN && trimmed.length() <= NAME_MAX && trimmed.matches(NAME_PATTERN);
    }

    /** SFR-01.2 (UT-01.2): a 10-digit phone starting with 078, 079, 072 or 073. */
    public boolean validatePhone(String phone) {
        return phone != null && phone.matches(PHONE_PATTERN);
    }

    /** SFR-01.3 (UT-01.3): create the customer; the phone must be unique. */
    public Customer register(String name, String phone, double distanceKm) {
        if (!validateName(name)) {
            throw new IllegalArgumentException("Name must be 2-50 letters");
        }
        if (!validatePhone(phone)) {
            throw new IllegalArgumentException("Phone must be 10 digits starting with 078, 079, 072 or 073");
        }
        if (distanceKm < 0) {
            throw new IllegalArgumentException("Distance from the depot cannot be negative");
        }
        if (customers.findByPhone(phone).isPresent()) {
            throw new IllegalStateException("Phone " + phone + " is already registered");
        }
        String id = String.format("C%03d", customers.count() + 1);
        Customer customer = new Customer(id, name.trim(), phone, distanceKm);
        customers.save(customer);
        return customer;
    }

    /** SFR-01.4 (UT-01.4): the customer's past orders, oldest first. */
    public List<Order> getPurchaseHistory(String customerId) {
        findCustomer(customerId);
        return orders.findByCustomer(customerId).stream()
                .sorted(Comparator.comparing(Order::getOrderDate).thenComparing(Order::getId))
                .toList();
    }

    public Customer findCustomer(String customerId) {
        return customers.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Customer " + customerId + " not found"));
    }

    public List<Customer> allCustomers() {
        return customers.findAll();
    }
}
