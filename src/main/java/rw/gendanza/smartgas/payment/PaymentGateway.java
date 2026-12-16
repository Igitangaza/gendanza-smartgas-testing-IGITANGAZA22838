package rw.gendanza.smartgas.payment;

/**
 * Mobile Money gateway. Release 1.0 uses FakeMoMoGateway; tests use a Mockito mock.
 * A real MTN MoMo API client can implement this later.
 */
public interface PaymentGateway {
    /** Asks the customer's phone to pay the amount; returns true only when the payment is confirmed. */
    boolean pay(String phone, long amountRwf);
}
