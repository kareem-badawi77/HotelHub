package hotelhub.pricing;

import hotelhub.domain.Room;

import java.math.BigDecimal;

// Decorator pattern - Component
// Calculates the subtotal (room charges + extras) without rounding.
public interface PriceCalculator {

    BigDecimal calculate(Room room, int nights);
}
