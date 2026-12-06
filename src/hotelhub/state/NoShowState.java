package hotelhub.state;

import hotelhub.domain.BookingStatus;

public final class NoShowState implements BookingState {
    @Override public BookingStatus status() { return BookingStatus.NO_SHOW; }
}
