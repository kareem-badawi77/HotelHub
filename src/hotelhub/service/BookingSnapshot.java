package hotelhub.service;

import hotelhub.domain.Booking;
import hotelhub.domain.BookingStatus;
import hotelhub.domain.RoomStatus;
import hotelhub.housekeeping.HousekeepingTask;
import java.util.Optional;

/** Only this booking's data is restored, never a copy of the entire repository. */
public record BookingSnapshot(Booking booking, boolean present, BookingStatus status,
                              RoomStatus roomStatus, Optional<HousekeepingTask> task,
                              Optional<PaymentReceipt> payment, Optional<RefundReceipt> refund) { }
