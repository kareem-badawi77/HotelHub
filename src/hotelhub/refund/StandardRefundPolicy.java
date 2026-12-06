package hotelhub.refund;

import java.math.BigDecimal;

// Strategy pattern - Concrete Strategy
// 7+ days -> 100%, 2-6 days -> 50%, less than 2 days -> 0%
public class StandardRefundPolicy implements RefundPolicy {

    private static final BigDecimal FULL = new BigDecimal("1.00");
    private static final BigDecimal HALF = new BigDecimal("0.50");
    private static final BigDecimal NONE = BigDecimal.ZERO;

    @Override
    public BigDecimal refundRate(long daysBeforeCheckIn) {
        if (daysBeforeCheckIn >= 7) {
            return FULL;
        }
        if (daysBeforeCheckIn >= 2) {
            return HALF;
        }
        return NONE;
    }

    @Override
    public String getName() {
        return "Standard refund";
    }
}
