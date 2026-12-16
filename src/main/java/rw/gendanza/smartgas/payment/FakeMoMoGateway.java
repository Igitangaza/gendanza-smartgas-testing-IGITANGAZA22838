package rw.gendanza.smartgas.payment;

/**
 * Simulated MoMo used by the console app. It approves every payment except phones ending in "0000",
 * which lets you try a declined payment in a demo.
 */
public class FakeMoMoGateway implements PaymentGateway {
    @Override
    public boolean pay(String phone, long amountRwf) {
        return phone != null && amountRwf > 0 && !phone.endsWith("0000");
    }
}
