package hotelhub.notification;

import java.util.List;
import java.util.Objects;

public final class BookingEvents {
    private final List<BookingObserver> observers;
    private final AuditLog audit;

    public BookingEvents(List<BookingObserver> observers, AuditLog audit) {
        this.observers = List.copyOf(observers);
        this.audit = Objects.requireNonNull(audit);
    }

    public void publish(BookingEvent event) {
        for (BookingObserver observer : observers) {
            try {
                observer.onBookingEvent(event);
            } catch (RuntimeException failure) {
                // Notification delivery must not roll back a paid booking or break history.
                audit.record("OBSERVER_FAILED", event.description() + ": " + failure.getMessage());
            }
        }
    }
}
