package hotelhub.pricing;

import hotelhub.domain.DateRange;
import hotelhub.domain.Guest;
import hotelhub.domain.MembershipLevel;

import java.math.BigDecimal;
import java.time.Month;
import java.util.Map;

// Strategy pattern - Concrete Strategy
// Order: summer season -> long stay -> membership discount
public class StandardPricingStrategy implements PricingStrategy {

    private static final BigDecimal SUMMER_FACTOR = new BigDecimal("1.20");
    private static final BigDecimal LONG_STAY_FACTOR = new BigDecimal("0.90");
    private static final int LONG_STAY_NIGHTS = 7;

    // Membership factors are kept in a map, so there is no switch on the level
    private static final Map<MembershipLevel, BigDecimal> MEMBERSHIP_FACTORS = Map.of(
            MembershipLevel.REGULAR, new BigDecimal("1.00"),
            MembershipLevel.SILVER, new BigDecimal("0.95"),
            MembershipLevel.GOLD, new BigDecimal("0.90")
    );

    @Override
    public BigDecimal applyAdjustments(BigDecimal subtotal, Guest guest, DateRange dates) {
        BigDecimal amount = subtotal;

        if (isSummer(dates)) {
            amount = amount.multiply(SUMMER_FACTOR);
        }

        if (dates.getNights() >= LONG_STAY_NIGHTS) {
            amount = amount.multiply(LONG_STAY_FACTOR);
        }

        BigDecimal membershipFactor = MEMBERSHIP_FACTORS.get(guest.getMembershipLevel());
        amount = amount.multiply(membershipFactor);

        return amount;
    }

    private boolean isSummer(DateRange dates) {
        Month month = dates.getCheckIn().getMonth();
        return month == Month.JULY || month == Month.AUGUST;
    }

    @Override
    public String getName() {
        return "Standard";
    }
}
