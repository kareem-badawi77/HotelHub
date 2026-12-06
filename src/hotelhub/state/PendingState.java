package hotelhub.state;

import hotelhub.domain.BookingStatus;

public final class PendingState implements BookingState {
    @Override public BookingStatus status() { return BookingStatus.PENDING; }
    @Override public BookingStatus pay() { return BookingStatus.CONFIRMED; }
    @Override public BookingStatus cancel() { return BookingStatus.CANCELLED; }
    @Override public boolean reservesDates() { return true; }
}
