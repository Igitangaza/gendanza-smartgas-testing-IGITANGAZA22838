package rw.gendanza.smartgas.service;

/** Thrown when the MoMo gateway does not confirm a payment (SEC-01). */
public class PaymentDeclinedException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public PaymentDeclinedException(String message) {
        super(message);
    }
}
