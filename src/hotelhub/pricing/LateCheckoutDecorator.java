package hotelhub.pricing;

import hotelhub.domain.Room;

import java.math.BigDecimal;

// Late checkout: 25 once per booking
public class LateCheckoutDecorator extends ExtraDecorator {

    private static final BigDecimal PRICE = new BigDecimal("25.00");

    public LateCheckoutDecorator(PriceCalculator wrapped) {
        super(wrapped);
    }

    @Override
    public BigDecimal calculate(Room room, int nights) {
        return wrapped.calculate(room, nights).add(PRICE);
    }
}
