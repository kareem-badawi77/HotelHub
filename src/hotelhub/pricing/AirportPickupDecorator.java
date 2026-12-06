package hotelhub.pricing;

import hotelhub.domain.Room;

import java.math.BigDecimal;

// Airport pickup: 20 once per booking
public class AirportPickupDecorator extends ExtraDecorator {

    private static final BigDecimal PRICE = new BigDecimal("20.00");

    public AirportPickupDecorator(PriceCalculator wrapped) {
        super(wrapped);
    }

    @Override
    public BigDecimal calculate(Room room, int nights) {
        return wrapped.calculate(room, nights).add(PRICE);
    }
}
