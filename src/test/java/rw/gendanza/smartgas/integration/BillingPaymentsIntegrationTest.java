package rw.gendanza.smartgas.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.Order;
import rw.gendanza.smartgas.model.OrderStatus;
import rw.gendanza.smartgas.model.PaymentMethod;
import rw.gendanza.smartgas.service.PaymentDeclinedException;

/** IT-04 (FR-04 Billing and Payments): BillingService inside the order flow, with the MoMo gateway mocked. */
class BillingPaymentsIntegrationTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 10);
    private static final String PHONE = "0791234567";

    @Test
    @DisplayName("IT-04 order total is billed correctly; a declined MoMo payment leaves it unpaid, a retry confirms it")
    void billingAndMoMoFlow() {
        SmartGasSystem sys = new SmartGasSystem();
        sys.inventory.restock(CylinderSize.KG6, 30, TODAY.minusMonths(1));
        String customerId = sys.customers.register("Eddy", PHONE, 3).getId();

        Order momoOrder = sys.orders.placeOrder(customerId, 6, 11, TODAY);
        assertEquals(95_050, momoOrder.getTotalRwf());     // 99,000 - 5% = 94,050 + 1,000 delivery

        when(sys.gateway.pay(PHONE, 95_050L)).thenReturn(false, true);   // declined first, then approved
        assertThrows(PaymentDeclinedException.class, () -> sys.orders.pay(momoOrder.getId(), PaymentMethod.MOMO, PHONE));
        assertEquals(OrderStatus.PENDING, momoOrder.getStatus());
        assertFalse(momoOrder.isPaid());

        sys.orders.pay(momoOrder.getId(), PaymentMethod.MOMO, PHONE);
        assertEquals(OrderStatus.CONFIRMED, momoOrder.getStatus());
        assertEquals(95_050, momoOrder.getPayment().amountRwf());
        verify(sys.gateway, times(2)).pay(PHONE, 95_050L);

        Order cashOrder = sys.orders.placeOrder(customerId, 6, 1, TODAY);
        sys.orders.pay(cashOrder.getId(), PaymentMethod.CASH, null);
        assertEquals(10_000, cashOrder.getPayment().amountRwf());
        assertThrows(IllegalStateException.class, () -> sys.orders.pay(cashOrder.getId(), PaymentMethod.CASH, null));
        verify(sys.gateway, times(2)).pay(any(), anyLong());       // cash never touched the gateway
    }
}
