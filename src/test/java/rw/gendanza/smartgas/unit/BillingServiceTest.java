package rw.gendanza.smartgas.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.Order;
import rw.gendanza.smartgas.model.OrderStatus;
import rw.gendanza.smartgas.model.Payment;
import rw.gendanza.smartgas.model.PaymentMethod;
import rw.gendanza.smartgas.payment.PaymentGateway;
import rw.gendanza.smartgas.service.BillingService;
import rw.gendanza.smartgas.service.PaymentDeclinedException;

/**
 * Unit tests for FR-04 BillingService (UT-04.1 .. UT-04.5). The MoMo PaymentGateway is a Mockito mock.
 * Together these tests cover 100% of BillingService's branches (NFR-07).
 */
@DisplayName("FR-04 BillingService - unit tests")
class BillingServiceTest {
    private static final String PHONE = "0781234567";

    private PaymentGateway gateway;
    private BillingService service;

    @BeforeEach
    void setUp() {
        gateway = mock(PaymentGateway.class);
        service = new BillingService(gateway);
    }

    @Test
    @DisplayName("UT-04.1 subtotal = unit price x quantity; refuses a missing size or quantity 0")
    void subtotal() {
        assertEquals(9_000, service.subtotal(CylinderSize.KG6, 1));
        assertEquals(1_050_000, service.subtotal(CylinderSize.KG15, 50));
        assertThrows(IllegalArgumentException.class, () -> service.subtotal(null, 1));
        assertThrows(IllegalArgumentException.class, () -> service.subtotal(CylinderSize.KG6, 0));
    }

    /** Boundary values 9/10/11 cylinders. */
    @ParameterizedTest(name = "{0} RWF for {1} cylinders -> {2} RWF")
    @CsvSource({"81000, 9, 81000", "90000, 10, 85500", "99000, 11, 94050"})
    @DisplayName("UT-04.2 applyBulkDiscount takes 5% off from 10 cylinders")
    void applyBulkDiscount(long subtotal, int quantity, long expected) {
        assertEquals(expected, service.applyBulkDiscount(subtotal, quantity));
    }

    /** Boundary values 99,999 / 100,000 / 100,001 RWF. */
    @ParameterizedTest(name = "{0} RWF -> fee {1} RWF")
    @CsvSource({"99999, 1000", "100000, 0", "100001, 0"})
    @DisplayName("UT-04.3 deliveryFee is 1,000 RWF, free from 100,000 RWF")
    void deliveryFee(long amount, long expectedFee) {
        assertEquals(expectedFee, service.deliveryFee(amount));
    }

    /** Decision table: discount (yes/no) x free delivery (yes/no). */
    @ParameterizedTest(name = "{0} kg x {1} = {2} RWF")
    @CsvSource({
            "6, 1, 10000",      // no discount, pays fee:  9,000 + 1,000
            "6, 11, 95050",     // discount, pays fee:     99,000 - 5% = 94,050 + 1,000
            "12, 6, 102000",    // no discount, free:      102,000
            "12, 10, 161500"})  // discount, free:         170,000 - 5% = 161,500
    @DisplayName("UT-04.4 calculateTotal = subtotal, then discount, then delivery fee")
    void calculateTotal(int kg, int quantity, long expected) {
        assertEquals(expected, service.calculateTotal(CylinderSize.fromKg(kg), quantity));
    }

    @Test
    @DisplayName("UT-04.5a processPayment records a confirmed MoMo payment or a cash payment and confirms the order")
    void processValidPayments() {
        Order momo = pendingOrder(19_000);
        when(gateway.pay(PHONE, 19_000L)).thenReturn(true);
        assertEquals(new Payment("ORD-0001", PaymentMethod.MOMO, 19_000L, PHONE),
                service.processPayment(momo, PaymentMethod.MOMO, PHONE));
        assertEquals(OrderStatus.CONFIRMED, momo.getStatus());

        Order cash = pendingOrder(10_000);
        assertEquals(PaymentMethod.CASH, service.processPayment(cash, PaymentMethod.CASH, null).method());
        assertEquals(OrderStatus.CONFIRMED, cash.getStatus());
        verify(gateway, times(1)).pay(any(), anyLong());       // cash never calls the gateway
    }

    @Test
    @DisplayName("UT-04.5b processPayment refuses a declined MoMo payment, a second payment, missing data and zero (SEC-01)")
    void processRefusedPayments() {
        Order order = pendingOrder(19_000);
        when(gateway.pay(PHONE, 19_000L)).thenReturn(false);
        assertThrows(PaymentDeclinedException.class, () -> service.processPayment(order, PaymentMethod.MOMO, PHONE));
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertFalse(order.isPaid());

        service.processPayment(order, PaymentMethod.CASH, null);
        assertThrows(IllegalStateException.class, () -> service.processPayment(order, PaymentMethod.CASH, null));
        assertThrows(IllegalArgumentException.class, () -> service.processPayment(null, PaymentMethod.CASH, null));
        assertThrows(IllegalArgumentException.class, () -> service.processPayment(pendingOrder(10_000), null, PHONE));
        assertThrows(IllegalStateException.class, () -> service.processPayment(pendingOrder(0), PaymentMethod.CASH, null));
    }

    private static Order pendingOrder(long total) {
        return new Order("ORD-0001", "C001", CylinderSize.KG6, 2, total, LocalDate.of(2026, 11, 10), List.of());
    }
}
