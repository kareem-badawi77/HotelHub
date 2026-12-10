package hotelhub.service;

import hotelhub.domain.Booking;
import hotelhub.domain.BookingStatus;
import hotelhub.domain.RoomStatus;
import hotelhub.housekeeping.HousekeepingTask;
import java.util.Optional;

/** Commands can retain snapshots. Only the service package can create them. */
public sealed interface BookingSnapshot permits CapturedBookingSnapshot {
    BookingService owner();
    Booking booking();
    boolean present();
    BookingStatus status();
    RoomStatus roomStatus();
    Optional<HousekeepingTask> task();
    Optional<PaymentReceipt> payment();
    Optional<RefundReceipt> refund();
}

record CapturedBookingSnapshot(BookingService owner, Booking booking, boolean present,
                               BookingStatus status, RoomStatus roomStatus, Optional<HousekeepingTask> task,
                               Optional<PaymentReceipt> payment, Optional<RefundReceipt> refund)
        implements BookingSnapshot { }
