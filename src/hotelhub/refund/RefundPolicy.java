package hotelhub.refund;

import java.math.BigDecimal;

// Strategy pattern - Strategy for refunds
// Returns the refund rate (1.00 = 100%) based on days left before check-in.
public interface RefundPolicy {

    BigDecimal refundRate(long daysBeforeCheckIn);

    String getName();
}
