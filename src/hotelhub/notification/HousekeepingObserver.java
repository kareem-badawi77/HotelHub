package hotelhub.notification;

import hotelhub.domain.BookingStatus;
import java.util.Objects;
import java.util.function.Consumer;

/** Tasks are mutated transactionally by the service; this observer informs staff. */
public final class HousekeepingObserver implements BookingObserver {
    private final Consumer<String> notifications;

    public HousekeepingObserver(Consumer<String> notifications) {
        this.notifications = Objects.requireNonNull(notifications);
    }

    @Override public void onBookingEvent(BookingEvent event) {
        if (event.before().filter(BookingStatus.CHECKED_OUT::equals).isPresent()
                || event.after().filter(BookingStatus.CHECKED_OUT::equals).isPresent()) {
            notifications.accept("Housekeeping: " + event.description()
                    + "; refresh the task list");
        }
    }
}
