package hotelhub.payment;

import hotelhub.domain.Money;

// Adapter pattern - Target
// Our own payment interface. The rest of the system only knows this,
// never the third-party SDK classes.
public interface PaymentGateway {

    PaymentResult charge(String reference, Money amount);

    PaymentResult refund(String transactionId, Money amount);

    String getName();
}
