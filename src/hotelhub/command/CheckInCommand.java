package hotelhub.command;

import hotelhub.domain.Booking;
import hotelhub.service.BookingService;

public final class CheckInCommand extends BookingCommand {
    private final int bookingId;
    public CheckInCommand(BookingService service, int bookingId) {
        super(service);
        this.bookingId = bookingId;
    }
    @Override public String name() { return "CHECK_IN booking=" + bookingId; }
    @Override protected Booking target() { return service().getBooking(bookingId); }
    @Override protected void perform() { service().checkIn(bookingId); }
}
