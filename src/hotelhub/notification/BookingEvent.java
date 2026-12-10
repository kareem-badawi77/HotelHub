package hotelhub.notification;

import hotelhub.domain.BookingStatus;
import hotelhub.domain.Guest;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** Immutable status values, rather than a reference to a mutable Booking. */
public record BookingEvent(int bookingId, Guest guest, int roomNumber,
                           Optional<BookingStatus> before, Optional<BookingStatus> after,
                           String operation, Instant occurredAt) {
    public BookingEvent {
        Objects.requireNonNull(guest);
        Objects.requireNonNull(before);
        Objects.requireNonNull(after);
        Objects.requireNonNull(operation);
        Objects.requireNonNull(occurredAt);
    }

    public String description() {
        return operation + " booking=" + bookingId + " room=" + roomNumber
                + " " + before.map(Enum::name).orElse("ABSENT")
                + " -> " + after.map(Enum::name).orElse("ABSENT");
    }
}
