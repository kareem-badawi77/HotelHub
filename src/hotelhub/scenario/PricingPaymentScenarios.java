package hotelhub.scenario;

import hotelhub.Main;
import hotelhub.domain.Booking;
import hotelhub.domain.DateRange;
import hotelhub.domain.Email;
import hotelhub.domain.Guest;
import hotelhub.domain.MembershipLevel;
import hotelhub.domain.Money;
import hotelhub.domain.Room;
import hotelhub.exception.PaymentOperationException;
import hotelhub.pricing.PricingService;
import hotelhub.pricing.RamadanOfferPricingStrategy;

import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.function.Supplier;

// Acceptance scenarios of Section 2: P1-P5, Y1-Y3, R1-R5
public final class PricingPaymentScenarios {

    private static final int YEAR = 2027;

    private static final String PAYFAST = "PayFast";
    private static final String GLOBALPAY = "GlobalPay";

    private int nextId = 1;
    private int passed;
    private int total;
    private final Path roomsFile;
    private final PrintStream out;
    private RetryPayment retry;

    private static final Guest REGULAR = new Guest("Ahmad", new Email("ahmad@mail.com"), null, MembershipLevel.REGULAR);
    private static final Guest SILVER = new Guest("Sara", new Email("sara@mail.com"), "0599000000", MembershipLevel.SILVER);
    private static final Guest GOLD = new Guest("Omar", new Email("omar@mail.com"), "0599111111", MembershipLevel.GOLD);

    public static void main(String[] args) {
        long failures = printResults(Path.of(System.getProperty("hotelhub.rooms", "rooms.txt")), System.out);
        if (failures != 0) {
            throw new IllegalStateException(failures + " pricing/payment scenarios failed");
        }
    }

    private PricingPaymentScenarios(Path roomsFile, PrintStream out) {
        this.roomsFile = roomsFile;
        this.out = out;
    }

    public static long printResults(Path roomsFile, PrintStream out) {
        return new PricingPaymentScenarios(roomsFile, out).runAll();
    }

    private long runAll() {
        runPricingScenarios();
        runPaymentScenarios();
        runRefundScenarios();

        out.println("Passed " + passed + "/" + total);
        return total - passed;
    }

    // ---------------- Pricing ----------------

    private void runPricingScenarios() {
        out.println("=== Pricing ===");
        check("P1", "174.00", () -> {
            Main.Application app = application(date(3, 1));
            return total(createP1(app.pricing(), room(app, 101)));
        });
        check("P2", "231.42", () -> total(createP2(application(date(3, 1)))));
        check("P3", "1702.56", () -> {
            Main.Application app = application(date(3, 1));
            return total(createP3(app.pricing(), room(app, 301)));
        });
        check("P4", "266.22", () -> {
            Main.Application app = application(date(3, 1));
            app.pricing().setStrategy(new RamadanOfferPricingStrategy());
            return total(createBooking(app.pricing(), REGULAR, room(app, 201), date(2, 15), 3,
                    false, false, false));
        });
        check("P5", "231.42", () -> {
            Main.Application app = application(date(3, 1));
            Booking p2 = createP2(app);
            app.pricing().setStrategy(new RamadanOfferPricingStrategy());
            return total(app.operations().bookings().getBooking(p2.getId()));
        });
    }

    // ---------------- Payments ----------------

    private void runPaymentScenarios() {
        out.println("=== Payments ===");
        check("Y1", "PayFast / CONFIRMED", () -> {
            Main.Application app = application(date(3, 1));
            var bookings = app.operations().bookings();
            Booking p1 = createP1(app.pricing(), room(app, 101));
            bookings.createBooking(p1);
            return bookings.pay(p1.getId()).providerId() + " / " + p1.getStatus();
        });
        check("Y2", "3784.50 / declined / PENDING / unpaid", this::declineOverLimit);
        check("Y3", "PayFast / CONFIRMED", () -> {
            if (retry == null) {
                return "Blocked: Y2 booking setup failed";
            }
            retry.app().payments().switchProvider(PAYFAST);
            Booking booking = retry.booking();
            return retry.app().operations().bookings().pay(booking.getId()).providerId()
                    + " / " + booking.getStatus();
        });
    }

    private String declineOverLimit() {
        Main.Application app = application(date(3, 1));
        var bookings = app.operations().bookings();
        var payments = app.payments();

        Booking y2 = createBooking(app.pricing(), REGULAR, room(app, 301), date(11, 1), 20,
                false, false, false);
        bookings.createBooking(y2);
        retry = new RetryPayment(app, y2);

        payments.switchProvider(GLOBALPAY);
        String y2Result;
        try {
            bookings.pay(y2.getId());
            y2Result = "paid";
        } catch (PaymentOperationException e) {
            out.println("   message: " + e.getMessage());
            y2Result = e.getMessage().contains("GlobalPay declined") ? "declined" : e.getMessage();
        }
        return total(y2) + " / " + y2Result + " / " + y2.getStatus()
                + " / " + (payments.isPaid(y2.getId()) ? "paid" : "unpaid");
    }

    // ---------------- Refunds ----------------

    private void runRefundScenarios() {
        out.println("=== Refunds ===");
        checkRegularRefund("R1", "174.00", date(3, 1));
        checkRegularRefund("R2", "87.00", date(3, 6));
        checkRegularRefund("R3", "0.00", date(3, 9));
        check("R4", "1702.56 / PayFast / CANCELLED", () -> {
            Main.Application gold = application(date(6, 30));
            return cancelPaidBooking(gold, createP3(gold.pricing(), room(gold, 301)));
        });
        check("R5", "CANCELLED / no refund", () -> {
            Main.Application app = application(date(3, 1));
            var bookings = app.operations().bookings();
            Booking pending = createP1(app.pricing(), room(app, 101));
            bookings.createBooking(pending);
            var refund = bookings.cancel(pending.getId());
            return pending.getStatus() + " / " + (refund.isEmpty() ? "no refund" : refund.orElseThrow().amount());
        });
    }

    private void checkRegularRefund(String id, String amount, LocalDate date) {
        check(id, amount + " / PayFast / CANCELLED", () -> {
            Main.Application app = application(date);
            return cancelPaidBooking(app, createP1(app.pricing(), room(app, 101)));
        });
    }

    private String cancelPaidBooking(Main.Application app, Booking booking) {
        var bookings = app.operations().bookings();
        bookings.createBooking(booking);
        bookings.pay(booking.getId());
        app.payments().switchProvider(GLOBALPAY);
        var refund = bookings.cancel(booking.getId()).orElseThrow();
        return refund.amount().getAmount().toPlainString() + " / " + refund.providerId() + " / " + booking.getStatus();
    }

    private Booking createP1(PricingService pricing, Room room) {
        return createBooking(pricing, REGULAR, room, date(3, 10), 3, false, false, false);
    }

    private Booking createP2(Main.Application app) {
        Booking p2 = createBooking(app.pricing(), SILVER, room(app, 201), date(11, 5), 2,
                true, false, false);
        return app.operations().bookings().createBooking(p2);
    }

    private Booking createP3(PricingService pricing, Room room) {
        return createBooking(pricing, GOLD, room, date(7, 1), 8, false, true, true);
    }

    private Main.Application application(LocalDate today) {
        Clock clock = Clock.fixed(today.atStartOfDay(ZoneId.systemDefault()).toInstant(),
                ZoneId.systemDefault());

        try {
            Main.Application app = Main.createProduction(roomsFile, clock,
                    (recipient, message) -> { }, (recipient, message) -> { }, message -> { });
            app.payments().switchProvider(PAYFAST);
            return app;
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private Booking createBooking(PricingService pricing, Guest guest, Room room,
                                         LocalDate checkIn, int nights,
                                         boolean extraBed, boolean airportPickup, boolean lateCheckout) {
        DateRange dates = new DateRange(checkIn, checkIn.plusDays(nights));
        Money totalPrice = pricing.calculateTotal(guest, room, dates, extraBed, airportPickup, lateCheckout);

        return new Booking.Builder(nextId++, guest, room, dates)
                .extraBed(extraBed)
                .airportPickup(airportPickup)
                .lateCheckout(lateCheckout)
                .totalPrice(totalPrice)
                .build();
    }

    private static Room room(Main.Application app, int number) {
        return app.operations().rooms().findByNumber(number)
                .orElseThrow(() -> new IllegalStateException("Acceptance room " + number + " is missing"));
    }

    private static LocalDate date(int month, int day) {
        return LocalDate.of(YEAR, month, day);
    }

    private static String total(Booking booking) {
        return booking.getTotalPrice().getAmount().toPlainString();
    }

    private void check(String name, String expected, Supplier<String> scenario) {
        String actual;
        try {
            actual = scenario.get();
        } catch (RuntimeException failure) {
            actual = failure.getClass().getSimpleName() + ": " + failure.getMessage();
        }
        total++;
        boolean ok = expected.equals(actual);
        if (ok) {
            passed++;
        }
        out.printf("%-10s expected: %-10s actual: %-10s %s%n",
                name, expected, actual, ok ? "PASS" : "FAIL");
    }

    private record RetryPayment(Main.Application app, Booking booking) { }
}
