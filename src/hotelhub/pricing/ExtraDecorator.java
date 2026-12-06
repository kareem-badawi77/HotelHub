package hotelhub.pricing;

import java.util.Objects;

// Decorator pattern - Base Decorator
// Every extra wraps another PriceCalculator and adds its own charge.
public abstract class ExtraDecorator implements PriceCalculator {

    protected final PriceCalculator wrapped;

    protected ExtraDecorator(PriceCalculator wrapped) {
        this.wrapped = Objects.requireNonNull(wrapped);
    }
}
