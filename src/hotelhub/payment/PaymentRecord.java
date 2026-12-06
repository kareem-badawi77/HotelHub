package hotelhub.payment;

import hotelhub.domain.Money;

import java.util.Objects;

// A successful payment of a booking.
// It remembers the gateway, so the refund goes back through the same provider
// even if the manager switches the provider later.
public final class PaymentRecord {

    private final int bookingId;
    private final PaymentGateway gateway;
    private final String transactionId;
    private final Money amount;

    public PaymentRecord(int bookingId, PaymentGateway gateway,
                         String transactionId, Money amount) {
        this.bookingId = bookingId;
        this.gateway = Objects.requireNonNull(gateway);
        this.transactionId = Objects.requireNonNull(transactionId);
        this.amount = Objects.requireNonNull(amount);
    }

    public int getBookingId() {
        return bookingId;
    }

    public PaymentGateway getGateway() {
        return gateway;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public Money getAmount() {
        return amount;
    }
}
