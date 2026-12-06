package hotelhub.state;

import hotelhub.domain.BookingStatus;

public final class ConfirmedState implements BookingState {
    @Override public BookingStatus status() { return BookingStatus.CONFIRMED; }
    @Override public BookingStatus checkIn() { return BookingStatus.CHECKED_IN; }
    @Override public BookingStatus cancel() { return BookingStatus.CANCELLED; }
    @Override public BookingStatus markNoShow() { return BookingStatus.NO_SHOW; }
    @Override public boolean reservesDates() { return true; }
}
