package hotelhub;

import hotelhub.command.BookingCommand;
import hotelhub.domain.Booking;
import hotelhub.domain.BookingStatus;
import hotelhub.domain.DateRange;
import hotelhub.domain.Email;
import hotelhub.domain.Guest;
import hotelhub.domain.MembershipLevel;
import hotelhub.domain.Money;
import hotelhub.exception.PaymentOperationException;
import hotelhub.payment.InMemoryPaymentRepository;
import hotelhub.payment.PaymentGateway;
import hotelhub.payment.PaymentResult;
import hotelhub.payment.PaymentService;
import hotelhub.pricing.RamadanOfferPricingStrategy;
import hotelhub.pricing.StandardPricingStrategy;
import hotelhub.scenario.PricingPaymentScenarios;
import hotelhub.service.BookingService;
import hotelhub.service.BookingSnapshot;
import hotelhub.ui.OperationsConsole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class FinalRegressionTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-03-01T00:00:00Z"), ZoneOffset.UTC);

    @ParameterizedTest
    @ValueSource(strings = {"a@b..com", "a@.example.com", "a@example.com.", "a@-example.com",
            "a@example-.com", "a..b@example.com", "a b@example.com"})
    void rejectsMalformedAddresses(String address) {
        assertThrows(IllegalArgumentException.class, () -> new Email(address));
    }

    @Test
    void acceptsEmailWithPlusAddressingAndDottedDomain() {
        String address = "a.b+hotel@bookings.example-hotel.com";
        assertEquals(address, new Email(address).getValue());
    }

    @Test
    void everyExtrasPromptRepeatsUntilAnExplicitYesOrNo() throws IOException {
        Main.Application app = application();
        var output = new ByteArrayOutputStream();
        String input = String.join("\n", "1", "2", "1", "101", "Ahmad", "a@example.com", "",
                "REGULAR", "2027-03-10", "2027-03-13", "typo", "YES", "", "no", "1", "Y",
                "Near the lobby", "0", "0");
        try (var out = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            new OperationsConsole(app.operations(), app.pricing(), app.payments(), app.reports(),
                    Map.of("1", new StandardPricingStrategy(), "2", new RamadanOfferPricingStrategy()),
                    CLOCK, new Scanner(input), out, ignored -> { }).run();
        }
        Booking booking = app.operations().bookings().getBooking(1);
        assertTrue(booking.hasExtraBed());
        assertFalse(booking.hasAirportPickup());
        assertTrue(booking.hasLateCheckout());
        assertEquals("Near the lobby", booking.getSpecialRequests());
        assertEquals(Money.of("255.20"), booking.getTotalPrice());
        assertEquals(3, output.toString(StandardCharsets.UTF_8).split("Enter yes or no", -1).length - 1);
    }

    @Test
    void statusChangesAndHistoryRestorationsRequireInternallyIssuedArguments() throws Exception {
        assertThrows(NoSuchMethodException.class,
                () -> Booking.class.getMethod("transitionTo", BookingStatus.class, BookingStatus.class));
        assertThrows(NoSuchMethodException.class,
                () -> BookingService.class.getMethod("restore", BookingSnapshot.class, BookingSnapshot.class, String.class));
        assertTrue(Arrays.stream(BookingService.StatusChange.class.getDeclaredConstructors())
                .allMatch(constructor -> Modifier.isPrivate(constructor.getModifiers())));
        assertTrue(Arrays.stream(BookingCommand.Restoration.class.getDeclaredConstructors())
                .allMatch(constructor -> Modifier.isPrivate(constructor.getModifiers())));
        assertTrue(BookingSnapshot.class.isSealed());
        var app = application();
        var bookings = app.operations().bookings();
        Booking booking = bookings.createBooking(booking(app, 1, "174.00"));
        bookings.cancel(1);
        assertThrows(PaymentOperationException.class, () -> app.payments().pay(booking));
        assertFalse(app.payments().isPaid(1));
        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
    }

    @Test
    void concurrentDirectPaymentCallsOnSharedRepositoryChargeOnce() throws Exception {
        var records = new InMemoryPaymentRepository();
        var charges = new AtomicInteger();
        PaymentGateway gateway = new PaymentGateway() {
            @Override public PaymentResult charge(String reference, Money amount) {
                return PaymentResult.success("TX-" + charges.incrementAndGet(), "Paid");
            }
            @Override public PaymentResult refund(String transactionId, Money amount) {
                throw new AssertionError("No refund expected");
            }
            @Override public String getName() { return "Counting provider"; }
        };
        var gateways = Map.of(gateway.getName(), gateway);
        var first = new PaymentService(gateways, gateway.getName(), records);
        var second = new PaymentService(gateways, gateway.getName(), records);
        Main.Application app = application();
        Booking booking = booking(app, 1, "174.00");
        var start = new CountDownLatch(1);
        var workers = Executors.newFixedThreadPool(2);
        try {
            var left = workers.submit(() -> { start.await(); return first.pay(booking); });
            var right = workers.submit(() -> { start.await(); return second.pay(booking); });
            start.countDown();
            assertSame(left.get(5, TimeUnit.SECONDS), right.get(5, TimeUnit.SECONDS));
            assertEquals(1, charges.get());
            assertEquals(1, records.findAll().size());
            assertThrows(PaymentOperationException.class, () -> first.pay(booking(app, 1, "175.00")));
            assertEquals(1, charges.get());
        } finally {
            workers.shutdownNow();
        }
    }

    @Test
    void acceptanceReportsFailureAndContinuesWithRemainingScenarios(@TempDir Path directory) throws IOException {
        Path rooms = Files.writeString(directory.resolve("rooms.txt"), "SINGLE;101\nDOUBLE;201\n");
        var output = new ByteArrayOutputStream();
        try (var out = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            assertEquals(4, PricingPaymentScenarios.printResults(rooms, out));
        }
        String transcript = output.toString(StandardCharsets.UTF_8);
        assertTrue(transcript.contains("Acceptance room 301 is missing"));
        assertTrue(transcript.contains("Blocked: Y2 booking setup failed"));
        assertTrue(transcript.lines().anyMatch(line -> line.startsWith("R5 ") && line.endsWith("PASS")));
        assertTrue(transcript.contains("Passed 9/13"));
    }

    private Main.Application application() throws IOException {
        return Main.createProduction(Path.of("rooms.txt"), CLOCK,
                (recipient, message) -> { }, (recipient, message) -> { }, message -> { });
    }

    private Booking booking(Main.Application app, int id, String amount) {
        return new Booking.Builder(id,
                new Guest("Ahmad", new Email("a@example.com"), null, MembershipLevel.REGULAR),
                app.operations().rooms().findByNumber(101).orElseThrow(),
                new DateRange(LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 13)))
                .totalPrice(Money.of(amount)).build();
    }
}
