package hotelhub.state;

import hotelhub.domain.BookingStatus;

public final class CheckedInState implements BookingState {
    @Override public BookingStatus status() { return BookingStatus.CHECKED_IN; }
    @Override public BookingStatus checkOut() { return BookingStatus.CHECKED_OUT; }
    @Override public boolean reservesDates() { return true; }
}
