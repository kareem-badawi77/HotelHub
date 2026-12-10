package hotelhub;

import hotelhub.command.CancelBookingCommand;
import hotelhub.command.CheckInCommand;
import hotelhub.command.CheckOutCommand;
import hotelhub.command.CreateBookingCommand;
import hotelhub.demo.Section3Scenarios;
import hotelhub.domain.Booking;
import hotelhub.domain.BookingStatus;
import hotelhub.domain.DateRange;
import hotelhub.domain.Email;
import hotelhub.domain.Guest;
import hotelhub.domain.MembershipLevel;
import hotelhub.domain.Money;
import hotelhub.domain.RoomStatus;
import hotelhub.domain.SingleRoom;
import hotelhub.exception.BookingNotFoundException;
import hotelhub.exception.CommandException;
import hotelhub.exception.HousekeepingException;
import hotelhub.exception.InvalidStateTransitionException;
import hotelhub.exception.PaymentOperationException;
import hotelhub.exception.RoomNotAvailableException;
import hotelhub.repository.InMemoryBookingRepository;
import hotelhub.service.OperationsContext;
import hotelhub.service.PaymentOperations;
import hotelhub.service.PaymentReceipt;
import hotelhub.service.RefundReceipt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

class BookingOperationsTest {
    private OperationsContext app;
    private TestPayments payments;
    private InMemoryBookingRepository bookingRecords;
    private final List<String> emails = new ArrayList<>();
    private final List<String> sms = new ArrayList<>();

    @BeforeEach void prepare() throws IOException {
        payments = new TestPayments();
        bookingRecords = new InMemoryBookingRepository();
        app = application("2027-03-10", payments);
    }

    private OperationsContext application(String date, TestPayments port) throws IOException {
        Clock clock = Clock.fixed(LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);
        return Main.createApplication(Path.of("rooms.txt"), clock, port,
                (recipient, message) -> emails.add(message),
                (recipient, message) -> sms.add(message), message -> { }, bookingRecords);
    }

    private Booking booking(int id, int room, int start, int end) {
        return new Booking.Builder(id,
                new Guest("Ahmad", new Email("ahmad@mail.com"), "0599000000", MembershipLevel.REGULAR),
                app.rooms().findByNumber(room).orElseThrow(),
                new DateRange(LocalDate.of(2027, 3, start), LocalDate.of(2027, 3, end)))
                .totalPrice(Money.of("174.00")).build();
    }

    private Booking create() {
        Booking booking = booking(1, 101, 10, 13);
        app.history().execute(new CreateBookingCommand(app.bookings(), booking));
        return booking;
    }

    private Booking checkIn() {
        Booking booking = create();
        app.bookings().pay(1);
        app.history().execute(new CheckInCommand(app.bookings(), 1));
        return booking;
    }

    private Booking checkOut() {
        Booking booking = checkIn();
        app.history().execute(new CheckOutCommand(app.bookings(), 1));
        return booking;
    }

    @TestFactory Stream<DynamicTest> instructorSection3Scenarios() {
        return new Section3Scenarios(Path.of("rooms.txt")).runAll().stream()
                .map(result -> DynamicTest.dynamicTest(result.id(), () ->
                        assertEquals(result.expected(), result.actual())));
    }

    @Test void declinedPaymentKeepsPendingAndDoesNotNotifyConfirmation() {
        Booking booking = create();
        payments.decline = true;
        assertThrows(PaymentOperationException.class, () -> app.bookings().pay(1));
        assertEquals(BookingStatus.PENDING, booking.getStatus());
        assertTrue(app.bookings().paymentFor(1).isEmpty());
        assertEquals(1, emails.size());
        assertEquals(RoomStatus.AVAILABLE, booking.getRoom().getStatus());
        assertTrue(app.audit().entries().stream().anyMatch(entry -> entry.action().equals("PAY_FAILED")));
    }

    @Test void paymentCannotBeRepeatedAfterConfirmation() {
        create();
        app.bookings().pay(1);
        assertThrows(InvalidStateTransitionException.class, () -> app.bookings().pay(1));
        assertEquals(1, payments.payCalls);
    }

    @ParameterizedTest @ValueSource(strings = {"2027-03-09", "2027-03-11"})
    void checkInMustBeOnScheduledDay(String today) throws IOException {
        app = application(today, payments);
        Booking booking = create();
        app.bookings().pay(1);
        assertThrows(InvalidStateTransitionException.class, () -> app.bookings().checkIn(1));
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        assertEquals(RoomStatus.AVAILABLE, booking.getRoom().getStatus());
    }

    @ParameterizedTest @ValueSource(strings = {"DIRTY", "MAINTENANCE", "OCCUPIED"})
    void checkInRejectsNonAvailableRoom(String status) {
        Booking booking = create();
        app.bookings().pay(1);
        booking.getRoom().setStatus(RoomStatus.valueOf(status));
        assertThrows(RoomNotAvailableException.class, () -> app.bookings().checkIn(1));
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        assertEquals(RoomStatus.valueOf(status), booking.getRoom().getStatus());
    }

    @Test void cannotCheckOutOrMarkNoShowWhilePending() {
        create();
        assertThrows(InvalidStateTransitionException.class, () -> app.bookings().checkOut(1));
        assertThrows(InvalidStateTransitionException.class, () -> app.bookings().markNoShow(1));
        assertTrue(app.housekeeping().tasks().isEmpty());
    }

    @Test void checkedInBookingCannotCancelOrBecomeNoShow() {
        Booking booking = checkIn();
        assertThrows(InvalidStateTransitionException.class, () -> app.bookings().cancel(1));
        assertThrows(InvalidStateTransitionException.class, () -> app.bookings().markNoShow(1));
        assertEquals(BookingStatus.CHECKED_IN, booking.getStatus());
        assertEquals(0, payments.refundCalls);
    }

    @ParameterizedTest @ValueSource(strings = {"2027-03-10", "2027-03-11"})
    void confirmedNoShowOnOrAfterArrivalNeverRefunds(String today) throws IOException {
        app = application(today, payments);
        Booking booking = create();
        app.bookings().pay(1);
        app.bookings().markNoShow(1);
        assertEquals(BookingStatus.NO_SHOW, booking.getStatus());
        assertEquals(0, payments.refundCalls);
        app.bookings().createBooking(booking(2, 101, 10, 13));
    }

    @Test void noShowBeforeArrivalIsRejected() throws IOException {
        app = application("2027-03-09", payments);
        Booking booking = create();
        app.bookings().pay(1);
        assertThrows(InvalidStateTransitionException.class, () -> app.bookings().markNoShow(1));
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
    }

    @Test void pendingCancellationDoesNotCallFinancialPortOrChangeRoom() {
        Booking booking = create();
        booking.getRoom().setStatus(RoomStatus.DIRTY);
        assertTrue(app.bookings().cancel(1).isEmpty());
        assertEquals(0, payments.refundCalls);
        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        assertEquals(RoomStatus.DIRTY, booking.getRoom().getStatus());
    }

    @Test void refundFailureDoesNotCancelOrEnterCommandHistory() {
        Booking booking = create();
        app.bookings().pay(1);
        payments.refundFailure = true;
        int commands = app.history().undoCount();
        assertThrows(PaymentOperationException.class, () -> app.history().execute(
                new CancelBookingCommand(app.bookings(), 1)));
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        assertTrue(app.bookings().refundFor(1).isEmpty());
        assertEquals(commands, app.history().undoCount());
    }

    @Test void refundUsesOriginalProviderAndInjectedDate() {
        create();
        PaymentReceipt receipt = app.bookings().pay(1);
        payments.activeProvider = "another-provider";
        app.bookings().cancel(1);
        assertEquals(receipt, payments.refundedPayment);
        assertEquals("first-provider", app.bookings().refundFor(1).orElseThrow().providerId());
        assertEquals(LocalDate.of(2027, 3, 10), payments.refundDate);
    }

    @Test void paidRefundBlocksUndoAndKeepsStacksUnchanged() {
        Booking booking = create();
        app.bookings().pay(1);
        payments.refund = Money.of("174.00");
        app.history().execute(new CancelBookingCommand(app.bookings(), 1));
        int count = app.history().undoCount();
        CommandException failure = assertThrows(CommandException.class, () -> app.history().undo());
        assertTrue(failure.getMessage().contains("refund has already been paid"));
        assertEquals(count, app.history().undoCount());
        assertEquals(0, app.history().redoCount());
        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
    }

    @Test void zeroRefundCancelUndoRedoDoesNotCallPortAgain() {
        Booking booking = create();
        app.bookings().pay(1);
        app.history().execute(new CancelBookingCommand(app.bookings(), 1));
        app.history().undo();
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        assertTrue(app.bookings().refundFor(1).isEmpty());
        app.history().redo();
        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        assertEquals(1, payments.refundCalls);
        assertEquals(1, payments.payCalls);
    }

    @Test void undoCreationRemovesBookingAndRedoRestoresSameInstance() {
        Booking booking = create();
        app.history().undo();
        assertThrows(BookingNotFoundException.class, () -> app.bookings().getBooking(1));
        assertTrue(app.bookings().bookings().isEmpty());
        app.history().redo();
        assertSame(booking, app.bookings().getBooking(1));
        assertEquals(BookingStatus.PENDING, booking.getStatus());
        assertEquals(3, emails.size());
    }

    @Test void cannotUndoCreationAcrossAnUntrackedPayment() {
        Booking booking = create();
        app.bookings().pay(1);
        assertThrows(CommandException.class, () -> app.history().undo());
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        assertTrue(app.bookings().paymentFor(1).isPresent());
    }

    @Test void multipleUndoRedoRestoreBookingRoomAndSingleTask() {
        Booking booking = checkOut();
        app.history().undo();
        app.history().undo();
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        assertEquals(RoomStatus.AVAILABLE, booking.getRoom().getStatus());
        assertTrue(app.housekeeping().tasks().isEmpty());
        app.history().redo();
        app.history().redo();
        assertEquals(BookingStatus.CHECKED_OUT, booking.getStatus());
        assertEquals(RoomStatus.DIRTY, booking.getRoom().getStatus());
        assertEquals(1, app.housekeeping().pendingTasks().size());
        assertTrue(app.audit().entries().stream().anyMatch(entry -> entry.action().equals("COMMAND_UNDO")));
        assertTrue(app.audit().entries().stream().anyMatch(entry -> entry.action().equals("COMMAND_REDO")));
    }

    @Test void newSuccessfulCommandClearsRedo() {
        create();
        app.history().undo();
        app.history().execute(new CreateBookingCommand(app.bookings(), booking(2, 102, 10, 13)));
        assertEquals(0, app.history().redoCount());
        assertThrows(CommandException.class, () -> app.history().redo());
    }

    @Test void failedCommandPreservesRedo() {
        create();
        app.history().undo();
        assertThrows(BookingNotFoundException.class, () -> app.history().execute(
                new CheckInCommand(app.bookings(), 999)));
        assertEquals(1, app.history().redoCount());
        app.history().redo();
        assertEquals(1, app.bookings().bookings().size());
    }

    @Test void cleaningAfterCheckoutMakesOldUndoStale() {
        Booking booking = checkOut();
        app.housekeeping().markCleaned(1);
        assertThrows(CommandException.class, () -> app.history().undo());
        assertEquals(BookingStatus.CHECKED_OUT, booking.getStatus());
        assertEquals(RoomStatus.AVAILABLE, booking.getRoom().getStatus());
        assertTrue(app.housekeeping().taskFor(1).orElseThrow().completed());
    }

    @Test void cannotRestoreCheckedInIfDatesHaveBeenReallocated() {
        Booking booking = checkOut();
        // Reproduce legacy data with overlapping dates that current creation now rejects.
        bookingRecords.save(booking(2, 101, 10, 13));
        assertThrows(RoomNotAvailableException.class, () -> app.history().undo());
        assertEquals(BookingStatus.CHECKED_OUT, booking.getStatus());
        assertEquals(1, app.housekeeping().tasks().size());
    }

    @Test void earlyCheckoutAndCleaningDoNotReleaseTheOriginalBookingDates() {
        checkOut();
        app.housekeeping().markCleaned(1);
        assertThrows(RoomNotAvailableException.class,
                () -> app.bookings().createBooking(booking(2, 101, 12, 14)));
        assertEquals(BookingStatus.PENDING, app.bookings().createBooking(booking(2, 101, 13, 14)).getStatus());
    }

    @Test void cancellationUndoCannotIntroduceAnOverlap() {
        Booking booking = create();
        app.history().execute(new CancelBookingCommand(app.bookings(), 1));
        app.bookings().createBooking(booking(2, 101, 10, 13));
        assertThrows(RoomNotAvailableException.class, () -> app.history().undo());
        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
    }

    @Test void repeatedCleaningIsRejectedAndDoesNotOverwriteMaintenance() {
        Booking booking = checkOut();
        booking.getRoom().setStatus(RoomStatus.MAINTENANCE);
        assertThrows(HousekeepingException.class, () -> app.housekeeping().markCleaned(1));
        assertFalse(app.housekeeping().taskFor(1).orElseThrow().completed());
        booking.getRoom().setStatus(RoomStatus.DIRTY);
        app.housekeeping().markCleaned(1);
        assertThrows(HousekeepingException.class, () -> app.housekeeping().markCleaned(1));
    }

    @Test void notificationFailureIsAuditedAndDoesNotLoseACommand() throws IOException {
        Clock clock = Clock.fixed(LocalDate.of(2027, 3, 10).atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);
        app = Main.createApplication(Path.of("rooms.txt"), clock, payments,
                (recipient, message) -> { throw new IllegalStateException("Mail transport down"); },
                (recipient, message) -> sms.add(message), message -> { });
        Booking booking = create();
        assertEquals(BookingStatus.PENDING, booking.getStatus());
        assertEquals(1, app.history().undoCount());
        assertEquals(1, sms.size());
        assertTrue(app.audit().entries().stream().anyMatch(entry -> entry.action().equals("OBSERVER_FAILED")));
    }

    @Test void collectionsAreUnmodifiable() {
        checkOut();
        assertThrows(UnsupportedOperationException.class, () -> app.bookings().bookings().clear());
        assertThrows(UnsupportedOperationException.class, () -> app.housekeeping().tasks().clear());
        assertThrows(UnsupportedOperationException.class, () -> app.audit().entries().clear());
        assertThrows(UnsupportedOperationException.class, () -> app.rooms().findAll().clear());
    }

    @Test void duplicateBookingIdCannotReplaceExistingBooking() {
        Booking original = create();
        assertThrows(InvalidStateTransitionException.class, () ->
                app.bookings().createBooking(booking(1, 102, 10, 13)));
        assertSame(original, app.bookings().getBooking(1));
    }

    @Test void bookingMustUseSharedRoomRatherThanADuplicateInstance() {
        Booking duplicate = new Booking.Builder(1,
                new Guest("Ahmad", new Email("a@mail.com"), null, MembershipLevel.REGULAR),
                new SingleRoom(101, RoomStatus.AVAILABLE),
                new DateRange(LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 13)))
                .totalPrice(Money.of("174.00")).build();
        assertThrows(RoomNotAvailableException.class, () -> app.bookings().createBooking(duplicate));
    }

    private static final class TestPayments implements PaymentOperations {
        private boolean decline;
        private boolean refundFailure;
        private int payCalls;
        private int refundCalls;
        private Money refund = Money.of("0.00");
        private String activeProvider = "first-provider";
        private PaymentReceipt refundedPayment;
        private LocalDate refundDate;

        @Override public PaymentReceipt pay(Booking booking, String key) {
            payCalls++;
            if (decline) { throw new PaymentOperationException("Payment declined"); }
            return new PaymentReceipt(activeProvider, key, booking.getTotalPrice());
        }

        @Override public RefundReceipt refund(Booking booking, PaymentReceipt receipt,
                                              LocalDate today, String key) {
            refundCalls++;
            if (refundFailure) { throw new PaymentOperationException("Refund failed"); }
            refundedPayment = receipt;
            refundDate = today;
            return new RefundReceipt(receipt.providerId(), key, refund);
        }
    }
}
