package rw.gendanza.smartgas.model;

/** A recorded payment for one order. Amount is in RWF (long, never double - NFR-02). */
public record Payment(String orderId, PaymentMethod method, long amountRwf, String phone) {
}
