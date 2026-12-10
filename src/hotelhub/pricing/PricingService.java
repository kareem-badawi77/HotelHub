package hotelhub.pricing;

import hotelhub.domain.DateRange;
import hotelhub.domain.Guest;
import hotelhub.domain.Money;
import hotelhub.domain.Room;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

// Strategy pattern - Context
// Calculates the final total of a new booking:
// 1. subtotal (room + extras)  2. strategy adjustments  3. VAT  4. round once
//
// The total is calculated BEFORE the booking is built, and stored in it
// with Booking.Builder.totalPrice(...). So switching the strategy later
// does not change the price of old bookings.
public class PricingService {

    private static final BigDecimal VAT_FACTOR = new BigDecimal("1.16");

    private PricingStrategy strategy;

    public PricingService(PricingStrategy initialStrategy) {
        this.strategy = Objects.requireNonNull(initialStrategy);
    }

    // The manager can switch the policy at runtime
    public void setStrategy(PricingStrategy strategy) {
        this.strategy = Objects.requireNonNull(strategy);
    }

    public PricingStrategy getStrategy() {
        return strategy;
    }

    public Money calculateTotal(Guest guest, Room room, DateRange dates,
                                boolean extraBed, boolean airportPickup, boolean lateCheckout) {

        int nights = Math.toIntExact(dates.getNights());

        PriceCalculator calculator = buildCalculator(extraBed, airportPickup, lateCheckout);
        BigDecimal subtotal = calculator.calculate(room, nights);

        BigDecimal adjusted = strategy.applyAdjustments(subtotal, guest, dates);
        BigDecimal withVat = adjusted.multiply(VAT_FACTOR);

        // The only rounding in the whole calculation
        return new Money(withVat.setScale(2, RoundingMode.HALF_UP));
    }

    // Wraps the base calculator with the chosen extras (any order works)
    private PriceCalculator buildCalculator(boolean extraBed, boolean airportPickup,
                                            boolean lateCheckout) {
        PriceCalculator calculator = new BasePriceCalculator();

        if (extraBed) {
            calculator = new ExtraBedDecorator(calculator);
        }
        if (airportPickup) {
            calculator = new AirportPickupDecorator(calculator);
        }
        if (lateCheckout) {
            calculator = new LateCheckoutDecorator(calculator);
        }

        return calculator;
    }
}
