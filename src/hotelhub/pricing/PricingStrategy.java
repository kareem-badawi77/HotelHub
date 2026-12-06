package hotelhub.pricing;

import hotelhub.domain.DateRange;
import hotelhub.domain.Guest;

import java.math.BigDecimal;

// Strategy pattern - Strategy
// Applies the pricing adjustments (step 2) to the subtotal. No rounding here.
public interface PricingStrategy {

    BigDecimal applyAdjustments(BigDecimal subtotal, Guest guest, DateRange dates);

    String getName();
}
