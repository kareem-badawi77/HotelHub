package hotelhub.pricing;

import hotelhub.domain.Room;

import java.math.BigDecimal;

// Decorator pattern - Concrete Component
// The room itself knows its charges (polymorphism, no type checks).
public class BasePriceCalculator implements PriceCalculator {

    @Override
    public BigDecimal calculate(Room room, int nights) {
        return room.calculatePrice(nights);
    }
}
