package hotelhub.refund;

import java.math.BigDecimal;

// Strategy pattern - Concrete Strategy
// Used for GOLD members: always 100%
public class FullRefundPolicy implements RefundPolicy {

    private static final BigDecimal FULL = new BigDecimal("1.00");

    @Override
    public BigDecimal refundRate(long daysBeforeCheckIn) {
        return FULL;
    }

    @Override
    public String getName() {
        return "Full refund";
    }
}
