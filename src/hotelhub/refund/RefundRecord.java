package hotelhub.refund;

import hotelhub.domain.Money;

import java.time.LocalDate;
import java.util.Objects;

// A refund given when a paid booking was cancelled (amount can be 0.00)
public final class RefundRecord {

    private final int bookingId;
    private final Money amount;
    private final LocalDate date;

    public RefundRecord(int bookingId, Money amount, LocalDate date) {
        this.bookingId = bookingId;
        this.amount = Objects.requireNonNull(amount);
        this.date = Objects.requireNonNull(date);
    }

    public int getBookingId() {
        return bookingId;
    }

    public Money getAmount() {
        return amount;
    }

    public LocalDate getDate() {
        return date;
    }

    // true if real money was sent back to the guest
    public boolean isPaidOut() {
        return amount.getAmount().signum() > 0;
    }
}
