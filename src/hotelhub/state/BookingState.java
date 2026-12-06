package hotelhub.state;

import hotelhub.domain.BookingStatus;
import hotelhub.exception.InvalidStateTransitionException;

/** Each concrete state authorizes its own transitions; there is no status switch. */
public interface BookingState {
    BookingStatus status();

    default BookingStatus pay() { throw rejected("pay"); }
    default BookingStatus checkIn() { throw rejected("check in"); }
    default BookingStatus checkOut() { throw rejected("check out"); }
    default BookingStatus cancel() { throw rejected("cancel"); }
    default BookingStatus markNoShow() { throw rejected("mark no-show"); }
    default boolean reservesDates() { return false; }

    private InvalidStateTransitionException rejected(String action) {
        return new InvalidStateTransitionException(
                "Cannot " + action + " a booking in state " + status());
    }
}
