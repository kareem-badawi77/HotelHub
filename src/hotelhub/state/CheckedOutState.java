package hotelhub.state;

import hotelhub.domain.BookingStatus;

public final class CheckedOutState implements BookingState {
    @Override public BookingStatus status() { return BookingStatus.CHECKED_OUT; }
    @Override public boolean reservesDates() { return true; }
}
