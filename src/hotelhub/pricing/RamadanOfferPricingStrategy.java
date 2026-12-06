package hotelhub.pricing;

import hotelhub.domain.DateRange;
import hotelhub.domain.Guest;

import java.math.BigDecimal;

// Strategy pattern - Concrete Strategy
// Replaces all standard adjustments with a single x0.85
public class RamadanOfferPricingStrategy implements PricingStrategy {

    private static final BigDecimal RAMADAN_FACTOR = new BigDecimal("0.85");

    @Override
    public BigDecimal applyAdjustments(BigDecimal subtotal, Guest guest, DateRange dates) {
        return subtotal.multiply(RAMADAN_FACTOR);
    }

    @Override
    public String getName() {
        return "Ramadan Offer";
    }
}
