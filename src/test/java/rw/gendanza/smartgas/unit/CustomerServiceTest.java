package rw.gendanza.smartgas.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import rw.gendanza.smartgas.model.Customer;
import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.Order;
import rw.gendanza.smartgas.repository.InMemoryCustomerRepository;
import rw.gendanza.smartgas.repository.InMemoryOrderRepository;
import rw.gendanza.smartgas.service.CustomerService;

/** Unit tests for FR-01 CustomerService: one test per SFR (UT-01.1 .. UT-01.4). */
@DisplayName("FR-01 CustomerService - unit tests")
class CustomerServiceTest {
    private InMemoryCustomerRepository customers;
    private InMemoryOrderRepository orders;
    private CustomerService service;

    @BeforeEach
    void setUp() {
        customers = new InMemoryCustomerRepository();
        orders = new InMemoryOrderRepository();
        service = new CustomerService(customers, orders);
    }

    /** Boundary values 1/2/50/51 letters + one invalid-character partition + missing name. */
    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(nullValues = "NULL", value = {
            "A, false",
            "Al, true",
            "AbcdefghijAbcdefghijAbcdefghijAbcdefghijAbcdefghij, true",
            "AbcdefghijAbcdefghijAbcdefghijAbcdefghijAbcdefghijA, false",
            "Eddy2, false",
            "NULL, false"})
    @DisplayName("UT-01.1 validateName accepts 2-50 letters only")
    void validateName(String name, boolean expected) {
        assertEquals(expected, service.validateName(name));
    }

    /** One valid partition + invalid partitions: wrong prefix, 9 digits, 11 digits, letters, missing. */
    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(nullValues = "NULL", value = {
            "0781234567, true",
            "0741234567, false",
            "078123456, false",
            "07812345678, false",
            "078123456a, false",
            "NULL, false"})
    @DisplayName("UT-01.2 validatePhone accepts 10 digits starting 078/079/072/073")
    void validatePhone(String phone, boolean expected) {
        assertEquals(expected, service.validatePhone(phone));
    }

    @Test
    @DisplayName("UT-01.3 register creates C001; refuses a duplicate phone and invalid data")
    void register() {
        Customer eddy = service.register(" Eddy Samuel ", "0781234567", 3.5);
        assertEquals("C001", eddy.getId());
        assertEquals("Eddy Samuel", eddy.getName());

        assertThrows(IllegalStateException.class, () -> service.register("Aline", "0781234567", 1));
        assertThrows(IllegalArgumentException.class, () -> service.register("A", "0791234567", 1));
        assertThrows(IllegalArgumentException.class, () -> service.register("Aline", "0741234567", 1));
        assertThrows(IllegalArgumentException.class, () -> service.register("Aline", "0791234567", -1));
        assertEquals(1, customers.count());
    }

    @Test
    @DisplayName("UT-01.4 getPurchaseHistory returns the customer's orders, oldest first")
    void purchaseHistory() {
        Customer eddy = service.register("Eddy", "0781234567", 1);
        orders.save(order("ORD-0001", eddy.getId(), LocalDate.of(2026, 11, 9)));
        orders.save(order("ORD-0002", "C999", LocalDate.of(2026, 11, 8)));
        orders.save(order("ORD-0003", eddy.getId(), LocalDate.of(2026, 11, 1)));

        List<Order> history = service.getPurchaseHistory(eddy.getId());

        assertEquals(List.of("ORD-0003", "ORD-0001"), history.stream().map(Order::getId).toList());
        assertThrows(IllegalArgumentException.class, () -> service.getPurchaseHistory("C999"));
        assertTrue(service.allCustomers().contains(eddy));
    }

    private static Order order(String id, String customerId, LocalDate date) {
        return new Order(id, customerId, CylinderSize.KG6, 1, 10_000, date, List.of());
    }
}
