package hotelhub.state;

import hotelhub.domain.BookingStatus;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Constructor-injected registry, populated by Main. */
public final class BookingStates {
    private final Map<BookingStatus, BookingState> states;

    public BookingStates(Collection<BookingState> states) {
        Map<BookingStatus, BookingState> registered = new EnumMap<>(BookingStatus.class);
        for (BookingState state : states) {
            Objects.requireNonNull(state, "State is required");
            if (registered.putIfAbsent(state.status(), state) != null) {
                throw new IllegalArgumentException("Duplicate state: " + state.status());
            }
        }
        if (registered.size() != BookingStatus.values().length) {
            throw new IllegalArgumentException("All booking states must be registered");
        }
        this.states = Map.copyOf(registered);
    }

    public BookingState get(BookingStatus status) {
        return Objects.requireNonNull(states.get(status), "Unknown booking state");
    }
}
