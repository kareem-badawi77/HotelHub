package hotelhub.demo;

import hotelhub.Main;
import hotelhub.command.CancelBookingCommand;
import hotelhub.command.CheckInCommand;
import hotelhub.command.CheckOutCommand;
import hotelhub.command.CreateBookingCommand;
import hotelhub.domain.Booking;
import hotelhub.domain.DateRange;
import hotelhub.domain.Email;
import hotelhub.domain.Guest;
import hotelhub.domain.MembershipLevel;
import hotelhub.exception.CommandException;
import hotelhub.exception.InvalidStateTransitionException;
import hotelhub.exception.RoomNotAvailableException;
import hotelhub.pricing.PricingService;
import hotelhub.service.OperationsContext;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Integrated lifecycle and command scenarios with a fresh application per case. */
public final class Section3Scenarios {
    private final Path roomsFile;
    public Section3Scenarios(Path roomsFile) { this.roomsFile = roomsFile; }

    public List<ScenarioResult> runAll() {
        List<ScenarioResult> results = new ArrayList<>();
        results.add(run("L1", "Rejected: overlapping dates", () -> {
            Fixture f = fresh("2027-03-10");
            f.context.bookings().createBooking(booking(f, 1, 201, 10, 13, true));
            try {
                f.context.bookings().createBooking(booking(f, 2, 201, 12, 14, true));
                return "Unexpectedly accepted";
            } catch (RoomNotAvailableException expected) {
                return expected.getMessage().contains("overlapping")
                        ? "Rejected: overlapping dates" : expected.getMessage();
            }
        }));
        results.add(run("L2", "Accepted: 2 bookings", () -> {
            Fixture f = fresh("2027-03-10");
            f.context.bookings().createBooking(booking(f, 1, 201, 10, 13, true));
            f.context.bookings().createBooking(booking(f, 2, 201, 13, 15, true));
            return "Accepted: " + f.context.bookings().bookings().size() + " bookings";
        }));
        results.add(run("L3", "Rejected: room 302 under maintenance", () -> {
            Fixture f = fresh("2027-03-10");
            try {
                f.context.bookings().createBooking(booking(f, 1, 302, 10, 13, true));
                return "Unexpectedly accepted";
            } catch (RoomNotAvailableException expected) {
                return expected.getMessage().contains("maintenance")
                        ? "Rejected: room 302 under maintenance" : expected.getMessage();
            }
        }));
        results.add(run("L4", "Rejected: PENDING check-in", () -> {
            Fixture f = fresh("2027-03-10");
            f.context.bookings().createBooking(booking(f, 1, 101, 10, 13, true));
            try {
                f.context.bookings().checkIn(1);
                return "Unexpectedly accepted";
            } catch (InvalidStateTransitionException expected) {
                return expected.getMessage().contains("PENDING")
                        ? "Rejected: PENDING check-in" : expected.getMessage();
            }
        }));
        results.add(run("L5", "CHECKED_OUT / DIRTY / tasks=1 / emails=4 / SMS=4 / steps=true", () -> {
            Fixture f = fullFlow();
            boolean logged = List.of("CREATE", "PAY", "CHECK_IN", "CHECK_OUT").stream()
                    .allMatch(action -> f.context.audit().entries().stream()
                            .anyMatch(entry -> entry.action().equals(action)));
            return status(f) + " / emails=" + f.emails.size() + " / SMS=" + f.sms.size()
                    + " / steps=" + logged;
        }));
        results.add(run("L6", "AVAILABLE / completed=true", () -> {
            Fixture f = fullFlow();
            f.context.housekeeping().markCleaned(1);
            return f.context.bookings().getBooking(1).getRoom().getStatus()
                    + " / completed=" + f.context.housekeeping().taskFor(1).orElseThrow().completed();
        }));
        results.add(run("L7", "CONFIRMED / emails=1 / SMS=0", () -> {
            Fixture f = fresh("2027-03-10");
            f.context.bookings().createBooking(booking(f, 1, 101, 10, 13, false));
            f.emails.clear();
            f.sms.clear();
            f.context.bookings().pay(1);
            return f.context.bookings().getBooking(1).getStatus()
                    + " / emails=" + f.emails.size() + " / SMS=" + f.sms.size();
        }));
        results.add(run("L8", "Rejected: invalid email", () -> {
            try {
                new Guest("Ahmad", new Email("ahmad.mail.com"), null, MembershipLevel.REGULAR);
                return "Unexpectedly accepted";
            } catch (IllegalArgumentException expected) {
                return expected.getMessage().equals("Invalid email")
                        ? "Rejected: invalid email" : expected.getMessage();
            }
        }));
        results.add(run("U1", "CHECKED_IN / OCCUPIED / tasks=0", () -> {
            Fixture f = fullFlow();
            f.context.history().undo();
            return status(f);
        }));
        results.add(run("U2", "CHECKED_OUT / DIRTY / tasks=1", () -> {
            Fixture f = fullFlow();
            f.context.history().undo();
            f.context.history().redo();
            return status(f);
        }));
        results.add(run("U3", "Refused: refund 174.00 already paid; CANCELLED", () -> {
            Fixture f = fresh("2027-03-01");
            f.context.history().execute(new CreateBookingCommand(f.context.bookings(),
                    booking(f, 1, 101, 10, 13, true)));
            f.context.bookings().pay(1);
            f.context.history().execute(new CancelBookingCommand(f.context.bookings(), 1));
            try {
                f.context.history().undo();
                return "Unexpectedly undone";
            } catch (CommandException expected) {
                if (!expected.getMessage().contains("refund has already been paid")) {
                    return expected.getMessage();
                }
                return "Refused: refund " + f.context.bookings().refundFor(1).orElseThrow()
                        .amount().getAmount().toPlainString() + " already paid; "
                        + f.context.bookings().getBooking(1).getStatus();
            }
        }));
        return List.copyOf(results);
    }

    public long printResults(PrintStream out) {
        out.println("HotelHub - Section 3 acceptance scenarios");
        List<ScenarioResult> results = runAll();
        for (ScenarioResult result : results) {
            out.println(result.id() + " " + (result.passed() ? "PASS" : "FAIL")
                    + " | expected: " + result.expected() + " | actual: " + result.actual());
        }
        long failures = results.stream().filter(result -> !result.passed()).count();
        out.println("Passed " + (results.size() - failures) + "/" + results.size());
        return failures;
    }

    private ScenarioResult run(String id, String expected, Supplier<String> scenario) {
        String actual;
        try { actual = scenario.get(); }
        catch (RuntimeException failure) { actual = failure.getClass().getSimpleName() + ": " + failure.getMessage(); }
        return new ScenarioResult(id, expected, actual, expected.equals(actual));
    }

    private Fixture fullFlow() {
        Fixture f = fresh("2027-03-10");
        f.context.history().execute(new CreateBookingCommand(f.context.bookings(),
                booking(f, 1, 101, 10, 13, true)));
        f.context.bookings().pay(1);
        f.context.history().execute(new CheckInCommand(f.context.bookings(), 1));
        f.context.history().execute(new CheckOutCommand(f.context.bookings(), 1));
        return f;
    }

    private String status(Fixture f) {
        Booking booking = f.context.bookings().getBooking(1);
        return booking.getStatus() + " / " + booking.getRoom().getStatus()
                + " / tasks=" + f.context.housekeeping().tasks().size();
    }

    private Booking booking(Fixture f, int id, int room, int startDay, int endDay, boolean phone) {
        Guest guest = new Guest("Ahmad", new Email("ahmad@mail.com"),
                phone ? "0599000000" : null, MembershipLevel.REGULAR);
        var selectedRoom = f.context.rooms().findByNumber(room).orElseThrow();
        var dates = new DateRange(LocalDate.of(2027, 3, startDay), LocalDate.of(2027, 3, endDay));
        return new Booking.Builder(id, guest, selectedRoom, dates)
                .totalPrice(f.pricing.calculateTotal(guest, selectedRoom, dates, false, false, false)).build();
    }

    private Fixture fresh(String date) {
        List<String> emails = new ArrayList<>();
        List<String> sms = new ArrayList<>();
        Clock clock = Clock.fixed(LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);
        try {
            Main.Application application = Main.createProduction(roomsFile, clock,
                    (recipient, message) -> emails.add(message),
                    (recipient, message) -> sms.add(message), message -> { });
            application.payments().switchProvider("PayFast");
            return new Fixture(application.operations(), application.pricing(), emails, sms);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private record Fixture(OperationsContext context, PricingService pricing, List<String> emails, List<String> sms) { }
}
