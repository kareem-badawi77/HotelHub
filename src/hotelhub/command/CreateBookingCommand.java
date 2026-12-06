package hotelhub.command;

import hotelhub.domain.Booking;
import hotelhub.service.BookingService;
import java.util.Objects;

public final class CreateBookingCommand extends BookingCommand {
    private final Booking booking;
    public CreateBookingCommand(BookingService service, Booking booking) {
        super(service);
        this.booking = Objects.requireNonNull(booking);
    }
    @Override public String name() { return "CREATE booking=" + booking.getId(); }
    @Override protected Booking target() { return booking; }
    @Override protected void perform() { service().createBooking(booking); }
}
