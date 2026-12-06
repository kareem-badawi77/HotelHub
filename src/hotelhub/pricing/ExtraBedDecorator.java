package hotelhub.pricing;

import hotelhub.domain.Room;

import java.math.BigDecimal;

// Extra bed: 15 per night
public class ExtraBedDecorator extends ExtraDecorator {

    private static final BigDecimal PRICE_PER_NIGHT = new BigDecimal("15.00");

    public ExtraBedDecorator(PriceCalculator wrapped) {
        super(wrapped);
    }

    @Override
    public BigDecimal calculate(Room room, int nights) {
        BigDecimal extra = PRICE_PER_NIGHT.multiply(BigDecimal.valueOf(nights));
        return wrapped.calculate(room, nights).add(extra);
    }
}
