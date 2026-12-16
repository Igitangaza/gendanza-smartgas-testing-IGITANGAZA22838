package rw.gendanza.smartgas.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import rw.gendanza.smartgas.model.OrderStatus;
import rw.gendanza.smartgas.repository.InMemoryCustomerRepository;
import rw.gendanza.smartgas.repository.InMemoryOrderRepository;
import rw.gendanza.smartgas.service.BillingService;
import rw.gendanza.smartgas.service.InventoryService;
import rw.gendanza.smartgas.service.OrderService;

/**
 * Unit tests for FR-02 OrderService: one test per SFR (UT-02.1 .. UT-02.4).
 * InventoryService and BillingService are Mockito mocks, so only OrderService's own logic is tested.
 */
@DisplayName("FR-02 OrderService - unit tests")
class OrderServiceTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 10);

    private InMemoryOrderRepository orders;
    private InventoryService inventory;
    private BillingService billing;
    private OrderService service;

    @BeforeEach
    void setUp() {
        orders = new InMemoryOrderRepository();
        InMemoryCustomerRepository customers = new InMemoryCustomerRepository();
        customers.save(new Customer("C001", "Eddy", "0781234567", 2.0));
        inventory = mock(InventoryService.class);
        billing = mock(BillingService.class);
        service = new OrderService(orders, customers, inventory, billing);
    }

    /** Boundary values for quantity (0/1/50/51) and the size partitions (6/12/15 valid, 7 invalid). */
    @ParameterizedTest(name = "{0} kg x {1} -> {2}")
    @CsvSource({"6, 1, true", "15, 50, true", "12, 0, false", "12, 51, false", "7, 10, false"})
    @DisplayName("UT-02.1 validateOrder accepts 6/12/15 kg and quantity 1-50")
    void validateOrder(int sizeKg, int quantity, boolean expected) {
        assertEquals(expected, service.validateOrder(sizeKg, quantity));
    }

    @Test
    @DisplayName("UT-02.2 placeOrder saves a PENDING order with its total; a failed order reserves nothing (SAF-02)")
    void placeOrder() {
        when(billing.calculateTotal(CylinderSize.KG12, 2)).thenReturn(35_000L);
        when(inventory.reserve(CylinderSize.KG12, 2, TODAY)).thenReturn(List.of("GZ-000001", "GZ-000002"));

        Order order = service.placeOrder("C001", 12, 2, TODAY);

        assertEquals("ORD-0001", order.getId());
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(35_000L, order.getTotalRwf());
        assertEquals(List.of("GZ-000001", "GZ-000002"), order.getCylinderSerials());

        assertThrows(IllegalArgumentException.class, () -> service.placeOrder("C001", 12, 51, TODAY));
        assertThrows(IllegalArgumentException.class, () -> service.placeOrder("C999", 12, 1, TODAY));
        assertThrows(IllegalArgumentException.class, () -> service.placeOrder("C001", 12, 1, null));
        verify(inventory).reserve(any(), anyInt(), any());          // only the valid order reserved stock
        assertEquals(1, orders.count());
    }

    /** State-transition testing: the valid transitions, the cancel path, and two invalid transitions. */
    @ParameterizedTest(name = "{0} -> {1} allowed = {2}")
    @CsvSource({
            "PENDING, CONFIRMED, true",
            "CONFIRMED, DISPATCHED, true",
            "DISPATCHED, DELIVERED, true",
            "PENDING, CANCELLED, true",
            "PENDING, DELIVERED, false",
            "DELIVERED, PENDING, false"})
    @DisplayName("UT-02.3 changeStatus allows only valid status changes")
    void changeStatus(OrderStatus from, OrderStatus to, boolean allowed) {
        saveOrderIn(from);

        if (allowed) {
            assertEquals(to, service.changeStatus("ORD-0001", to).getStatus());
            if (to == OrderStatus.DELIVERED) {
                verify(inventory).markSold(List.of("GZ-000001", "GZ-000002"));   // delivered cylinders are sold
            }
        } else {
            assertThrows(IllegalStateException.class, () -> service.changeStatus("ORD-0001", to));
            assertEquals(from, service.findOrder("ORD-0001").getStatus());
        }
    }

    @ParameterizedTest(name = "cancel from {0} -> allowed = {1}")
    @CsvSource({"PENDING, true", "CONFIRMED, true", "DISPATCHED, false", "DELIVERED, false"})
    @DisplayName("UT-02.4 cancelOrder cancels only PENDING/CONFIRMED orders and releases their stock")
    void cancelOrder(OrderStatus from, boolean allowed) {
        saveOrderIn(from);

        if (allowed) {
            assertEquals(OrderStatus.CANCELLED, service.cancelOrder("ORD-0001").getStatus());
            verify(inventory).release(List.of("GZ-000001", "GZ-000002"));
        } else {
            assertThrows(IllegalStateException.class, () -> service.cancelOrder("ORD-0001"));
            verify(inventory, never()).release(any());
        }
    }

    /** Saves ORD-0001 and moves it along the allowed path to the wanted status. */
    private void saveOrderIn(OrderStatus target) {
        Order order = new Order("ORD-0001", "C001", CylinderSize.KG6, 2, 19_000, TODAY,
                List.of("GZ-000001", "GZ-000002"));
        for (OrderStatus step : List.of(OrderStatus.CONFIRMED, OrderStatus.DISPATCHED, OrderStatus.DELIVERED)) {
            if (order.getStatus() == target) {
                break;
            }
            order.moveTo(step);
        }
        orders.save(order);
    }
}
