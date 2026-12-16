package rw.gendanza.smartgas.service;

import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.Order;
import rw.gendanza.smartgas.model.OrderStatus;
import rw.gendanza.smartgas.model.Payment;
import rw.gendanza.smartgas.model.PaymentMethod;
import rw.gendanza.smartgas.payment.PaymentGateway;

/**
 * FR-04 Billing and Payments: totals and payments. Tested by IT-04. Money is long RWF (NFR-02).
 * NFR-07 requires 100% branch coverage on this class.
 */
public class BillingService {
    static final int BULK_MIN_QTY = 10;
    static final long BULK_DISCOUNT_PERCENT = 5;
    static final long DELIVERY_FEE_RWF = 1_000;
    static final long FREE_DELIVERY_FROM_RWF = 100_000;

    private final PaymentGateway gateway;

    public BillingService(PaymentGateway gateway) {
        this.gateway = gateway;
    }

    /** SFR-04.1 (UT-04.1): subtotal = unit price x quantity. */
    public long subtotal(CylinderSize size, int quantity) {
        if (size == null || quantity < 1) {
            throw new IllegalArgumentException("Size is required and quantity must be at least 1");
        }
        return size.unitPriceRwf() * quantity;
    }

    /** SFR-04.2 (UT-04.2): 5% off when 10 or more cylinders are ordered. */
    public long applyBulkDiscount(long subtotal, int quantity) {
        if (quantity >= BULK_MIN_QTY) {
            return subtotal - subtotal * BULK_DISCOUNT_PERCENT / 100;
        }
        return subtotal;
    }

    /** SFR-04.3 (UT-04.3): delivery costs 1,000 RWF; free when the (discounted) amount is 100,000 RWF or more. */
    public long deliveryFee(long amountAfterDiscount) {
        return amountAfterDiscount >= FREE_DELIVERY_FROM_RWF ? 0 : DELIVERY_FEE_RWF;
    }

    /** SFR-04.4 (UT-04.4): total = subtotal, then bulk discount, then delivery fee. */
    public long calculateTotal(CylinderSize size, int quantity) {
        long discounted = applyBulkDiscount(subtotal(size, quantity), quantity);
        return discounted + deliveryFee(discounted);
    }

    /**
     * SFR-04.5 (UT-04.5): record a MoMo (through the gateway) or cash payment and confirm the order.
     * SEC-01: MoMo is recorded only when the gateway confirms; amounts are never zero or negative.
     */
    public Payment processPayment(Order order, PaymentMethod method, String phone) {
        if (order == null || method == null) {
            throw new IllegalArgumentException("Order and payment method are required");
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new IllegalStateException("Order " + order.getId() + " is " + order.getStatus() + " and cannot be paid");
        }
        long amount = order.getTotalRwf();
        if (amount <= 0) {
            throw new IllegalStateException("Payment amount must be positive");
        }
        if (method == PaymentMethod.MOMO && !gateway.pay(phone, amount)) {
            throw new PaymentDeclinedException("MoMo payment of " + amount + " RWF was not confirmed");
        }
        Payment payment = new Payment(order.getId(), method, amount, method == PaymentMethod.MOMO ? phone : null);
        order.setPayment(payment);
        order.moveTo(OrderStatus.CONFIRMED);
        return payment;
    }
}
