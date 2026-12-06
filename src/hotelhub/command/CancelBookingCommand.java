package hotelhub.command;

import hotelhub.domain.Booking;
import hotelhub.service.BookingService;

public final class CancelBookingCommand extends BookingCommand {
    private final int bookingId;
    public CancelBookingCommand(BookingService service, int bookingId) {
        super(service);
        this.bookingId = bookingId;
    }
    @Override public String name() { return "CANCEL booking=" + bookingId; }
    @Override protected Booking target() { return service().getBooking(bookingId); }
    @Override protected void perform() { service().cancel(bookingId); }
}
