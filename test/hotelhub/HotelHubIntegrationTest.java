package hotelhub;

import hotelhub.command.CancelBookingCommand;
import hotelhub.domain.Booking;
import hotelhub.domain.BookingStatus;
import hotelhub.domain.DateRange;
import hotelhub.domain.Email;
import hotelhub.domain.Guest;
import hotelhub.domain.MembershipLevel;
import hotelhub.domain.Money;
import hotelhub.exception.CommandException;
import hotelhub.exception.PaymentOperationException;
import hotelhub.pricing.RamadanOfferPricingStrategy;
import hotelhub.pricing.StandardPricingStrategy;
import hotelhub.ui.OperationsConsole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotelHubIntegrationTest {
    private static final Guest GUEST = new Guest(
            "Ahmad", new Email("ahmad@example.com"), null, MembershipLevel.REGULAR);

    @Test
    void declinedPaymentStaysPendingAndCanBeRetriedThroughAnotherProvider() throws IOException {
        Main.Application app = application("2027-03-01");
        var bookings = app.operations().bookings();
        Booking booking = create(app, 1, 301, "2027-11-01", "2027-11-21");
        app.payments().switchProvider("GlobalPay");
        var decline = assertThrows(PaymentOperationException.class, () -> bookings.pay(booking.getId()));
        assertTrue(decline.getMessage().contains("over limit"));
        assertEquals(BookingStatus.PENDING, booking.getStatus());
        assertFalse(app.payments().isPaid(booking.getId()));
        assertTrue(bookings.paymentFor(booking.getId()).isEmpty());

        app.payments().switchProvider("PayFast");
        assertEquals(Money.of("3784.50"), bookings.pay(booking.getId()).amount());
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
    }

    @Test
    void cancellationUsesOriginalGlobalPayTransactionAndPositiveRefundBlocksUndo() throws IOException {
        Main.Application app = application("2027-03-06");
        var bookings = app.operations().bookings();
        var history = app.operations().history();
        Booking booking = create(app, 1, 101, "2027-03-10", "2027-03-13");
        app.payments().switchProvider("GlobalPay");
        var payment = bookings.pay(booking.getId());

        app.payments().switchProvider("PayFast");
        history.execute(new CancelBookingCommand(bookings, booking.getId()));
        var refund = bookings.refundFor(booking.getId()).orElseThrow();
        assertEquals("GlobalPay", refund.providerId());
        assertEquals(payment.transactionId(), refund.transactionId());
        assertEquals(Money.of("87.00"), refund.amount());
        assertThrows(CommandException.class, () -> history.undo());
        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
    }

    @Test
    void zeroRefundCancellationCanBeUndoneAndRedoneWithTheOriginalPayment() throws IOException {
        Main.Application app = application("2027-03-09");
        var bookings = app.operations().bookings();
        var history = app.operations().history();
        Booking booking = create(app, 1, 101, "2027-03-10", "2027-03-13");
        var payment = bookings.pay(1);
        history.execute(new CancelBookingCommand(bookings, 1));
        var refund = bookings.refundFor(1).orElseThrow();
        assertEquals(Money.of("0.00"), refund.amount());

        history.undo();
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        assertEquals(payment, bookings.paymentFor(1).orElseThrow());
        assertTrue(bookings.refundFor(1).isEmpty());

        history.redo();
        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        assertEquals(payment, bookings.paymentFor(1).orElseThrow());
        assertEquals(refund, bookings.refundFor(1).orElseThrow());
    }

    @Test
    void consoleUsesActivePricingForNewBookingsAndExportsThePrintedReport(@TempDir Path directory)
            throws IOException {
        Main.Application app = application("2027-03-01");
        Path export = directory.resolve("march.txt");
        String input = """
                1
                2
                1
                101
                Ahmad
                ahmad@example.com

                REGULAR
                2027-03-30
                2027-04-02
                n
                n
                n

                3
                1
                0
                3
                5
                2
                0
                1
                2
                2
                102
                Ahmad
                ahmad@example.com

                REGULAR
                2027-03-10
                2027-03-13
                n
                n
                n

                0
                3
                7
                2027-03
                %s
                0
                0
                """.formatted(export);
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        try (PrintStream out = new PrintStream(captured, true, StandardCharsets.UTF_8)) {
            new OperationsConsole(app.operations(), app.pricing(), app.payments(), app.reports(),
                    Map.of("1", new StandardPricingStrategy(), "2", new RamadanOfferPricingStrategy()),
                    clock("2027-03-01"), new Scanner(input), out, ignored -> { }).run();
        }
        assertEquals(Money.of("174.00"), app.operations().bookings().getBooking(1).getTotalPrice());
        assertEquals(Money.of("147.90"), app.operations().bookings().getBooking(2).getTotalPrice());
        String report = Files.readString(export);
        assertTrue(captured.toString(StandardCharsets.UTF_8).contains(report));
        assertTrue(report.contains("Booked room-nights: 5 / 248"));
        assertTrue(report.contains("Occupancy: 2.02%"));
        assertTrue(report.contains("Net revenue: 174.00 USD"));
        assertTrue(app.reports().render(YearMonth.of(2027, 4)).contains("Booked room-nights: 1 / 240"));
    }

    @Test
    void reportDeductsRefundsInTheCancellationMonth() throws IOException {
        Main.Application app = application("2027-03-31");
        var bookings = app.operations().bookings();
        create(app, 1, 101, "2027-04-10", "2027-04-13");
        bookings.pay(1);
        bookings.cancel(1);
        String march = app.reports().render(YearMonth.of(2027, 3));
        assertTrue(march.contains("Refunds (cancellation month): 174.00 USD"));
        assertTrue(march.contains("Net revenue: -174.00 USD"));
        String april = app.reports().render(YearMonth.of(2027, 4));
        assertTrue(april.contains("Booked room-nights: 0 / 240"));
        assertTrue(april.contains("Net revenue: 0.00 USD"));
    }

    private static Main.Application application(String date) throws IOException {
        Main.Application app = Main.createProduction(Path.of("rooms.txt"), clock(date),
                (recipient, message) -> { }, (recipient, message) -> { }, message -> { });
        app.payments().switchProvider("PayFast");
        return app;
    }

    private static Clock clock(String date) {
        return Clock.fixed(LocalDate.parse(date).atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    }

    private static Booking create(Main.Application app, int id, int roomNumber, String start, String end) {
        var room = app.operations().rooms().findByNumber(roomNumber).orElseThrow();
        var dates = new DateRange(LocalDate.parse(start), LocalDate.parse(end));
        Money total = app.pricing().calculateTotal(GUEST, room, dates, false, false, false);
        Booking booking = new Booking.Builder(id, GUEST, room, dates).totalPrice(total).build();
        return app.operations().bookings().createBooking(booking);
    }
}
