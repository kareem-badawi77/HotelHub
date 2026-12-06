package hotelhub.state;

import hotelhub.domain.BookingStatus;

public final class CancelledState implements BookingState {
    @Override public BookingStatus status() { return BookingStatus.CANCELLED; }
}
