package hotelhub.service;

import hotelhub.command.BookingCommand.Restoration;
import hotelhub.domain.Booking;
import hotelhub.domain.BookingStatus;
import hotelhub.domain.DateRange;
import hotelhub.domain.Room;
import hotelhub.domain.RoomStatus;
import hotelhub.exception.BookingNotFoundException;
import hotelhub.exception.CommandException;
import hotelhub.exception.InvalidStateTransitionException;
import hotelhub.exception.PaymentOperationException;
import hotelhub.exception.RoomNotAvailableException;
import hotelhub.housekeeping.HousekeepingService;
import hotelhub.notification.AuditLog;
import hotelhub.notification.BookingEvent;
import hotelhub.notification.BookingEvents;
import hotelhub.repository.BookingRepository;
import hotelhub.repository.RoomRepository;
import hotelhub.state.BookingState;
import hotelhub.state.BookingStates;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/** Application operations. State objects authorize transitions; ports perform IO. */
public final class BookingService {
    /** Created only after this service authorizes an operation or validates a restoration. */
    public static final class StatusChange {
        private final Booking booking;
        private final BookingStatus expected;
        private final BookingStatus next;

        private StatusChange(Booking booking, BookingStatus expected, BookingStatus next) {
            this.booking = booking;
            this.expected = expected;
            this.next = next;
        }

        public Booking booking() { return booking; }
        public BookingStatus expected() { return expected; }
        public BookingStatus next() { return next; }
    }
    private final BookingRepository bookings;
    private final RoomRepository rooms;
    private final BookingStates states;
    private final PaymentOperations paymentOperations;
    private final HousekeepingService housekeeping;
    private final BookingEvents events;
    private final AuditLog audit;
    private final Clock clock;
    private final Map<Integer, PaymentReceipt> payments = new HashMap<>();
    private final Map<Integer, RefundReceipt> refunds = new HashMap<>();

    public BookingService(BookingRepository bookings, RoomRepository rooms,
                          BookingStates states, PaymentOperations paymentOperations,
                          HousekeepingService housekeeping, BookingEvents events,
                          AuditLog audit, Clock clock) {
        this.bookings = Objects.requireNonNull(bookings);
        this.rooms = Objects.requireNonNull(rooms);
        this.states = Objects.requireNonNull(states);
        this.paymentOperations = Objects.requireNonNull(paymentOperations);
        this.housekeeping = Objects.requireNonNull(housekeeping);
        this.events = Objects.requireNonNull(events);
        this.audit = Objects.requireNonNull(audit);
        this.clock = Objects.requireNonNull(clock);
    }

    public Booking getBooking(int id) {
        return bookings.findById(id).orElseThrow(() ->
                new BookingNotFoundException("Booking not found: " + id));
    }

    public List<Booking> bookings() { return bookings.findAll(); }
    public Optional<PaymentReceipt> paymentFor(int id) { return Optional.ofNullable(payments.get(id)); }
    public Optional<RefundReceipt> refundFor(int id) { return Optional.ofNullable(refunds.get(id)); }

    public Booking createBooking(Booking booking) {
        return logged("CREATE", () -> {
            Objects.requireNonNull(booking, "Booking is required");
            if (bookings.findById(booking.getId()).isPresent()) {
                throw new InvalidStateTransitionException("Booking ID already exists: " + booking.getId());
            }
            if (booking.getStatus() != BookingStatus.PENDING) {
                throw new InvalidStateTransitionException("A new booking must be PENDING");
            }
            requireCanonicalRoom(booking.getRoom());
            requireBookable(booking.getRoom());
            requireNoOverlap(booking.getRoom(), booking.getDateRange(), booking.getId());
            bookings.save(booking);
            publish(booking, Optional.empty(), Optional.of(booking.getStatus()), "CREATE");
            return booking;
        });
    }

    public PaymentReceipt pay(int bookingId) {
        return logged("PAY", () -> {
            Booking booking = getBooking(bookingId);
            BookingStatus next = state(booking).pay();
            PaymentReceipt receipt = Objects.requireNonNull(
                    paymentOperations.pay(booking, "booking:" + bookingId + ":payment"),
                    "Payment port must return a receipt");
            if (!receipt.amount().equals(booking.getTotalPrice())) {
                throw new PaymentOperationException("Payment receipt does not match the booking total");
            }
            payments.put(bookingId, receipt);
            transition(booking, next, "PAY");
            return receipt;
        });
    }

    public void checkIn(int bookingId) {
        logged("CHECK_IN", () -> {
            Booking booking = getBooking(bookingId);
            BookingStatus next = state(booking).checkIn();
            LocalDate today = LocalDate.now(clock);
            if (!today.equals(booking.getDateRange().getCheckIn())) {
                throw new InvalidStateTransitionException("Check-in is allowed only on "
                        + booking.getDateRange().getCheckIn() + "; today is " + today);
            }
            Room room = booking.getRoom();
            if (room.getStatus() != RoomStatus.AVAILABLE) {
                throw new RoomNotAvailableException("Check-in requires a clean AVAILABLE room; room "
                        + room.getNumber() + " is " + room.getStatus());
            }
            requireNoOverlap(room, booking.getDateRange(), bookingId);
            room.setStatus(RoomStatus.OCCUPIED);
            transition(booking, next, "CHECK_IN");
            return null;
        });
    }

    public void checkOut(int bookingId) {
        logged("CHECK_OUT", () -> {
            Booking booking = getBooking(bookingId);
            BookingStatus next = state(booking).checkOut();
            if (booking.getRoom().getStatus() != RoomStatus.OCCUPIED) {
                throw new RoomNotAvailableException("Cannot check out: room is not OCCUPIED");
            }
            housekeeping.requireNoTask(bookingId);
            housekeeping.schedule(bookingId, booking.getRoom().getNumber());
            booking.getRoom().setStatus(RoomStatus.DIRTY);
            transition(booking, next, "CHECK_OUT");
            return null;
        });
    }

    public Optional<RefundReceipt> cancel(int bookingId) {
        return logged("CANCEL", () -> {
            Booking booking = getBooking(bookingId);
            BookingStatus next = state(booking).cancel();
            Optional<PaymentReceipt> payment = paymentFor(bookingId);
            Optional<RefundReceipt> refund = payment.map(receipt -> {
                RefundReceipt result = Objects.requireNonNull(paymentOperations.refund(booking,
                        receipt, LocalDate.now(clock), "booking:" + bookingId + ":refund"));
                if (!result.providerId().equals(receipt.providerId())) {
                    throw new PaymentOperationException("Refund must use the original payment provider");
                }
                if (result.amount().getAmount().compareTo(receipt.amount().getAmount()) > 0) {
                    throw new PaymentOperationException("Refund exceeds the amount paid");
                }
                return result;
            });
            refund.ifPresent(receipt -> refunds.put(bookingId, receipt));
            transition(booking, next, "CANCEL");
            return refund;
        });
    }

    public void markNoShow(int bookingId) {
        logged("NO_SHOW", () -> {
            Booking booking = getBooking(bookingId);
            BookingStatus next = state(booking).markNoShow();
            if (LocalDate.now(clock).isBefore(booking.getDateRange().getCheckIn())) {
                throw new InvalidStateTransitionException("No-show is allowed on or after "
                        + booking.getDateRange().getCheckIn());
            }
            transition(booking, next, "NO_SHOW");
            return null;
        });
    }

    public BookingSnapshot snapshot(Booking booking) {
        Optional<Booking> stored = bookings.findById(booking.getId());
        if (stored.isPresent() && stored.get() != booking) {
            throw new CommandException("Another booking uses ID " + booking.getId());
        }
        return new CapturedBookingSnapshot(this, booking, stored.isPresent(), booking.getStatus(),
                booking.getRoom().getStatus(), housekeeping.taskFor(booking.getId()),
                paymentFor(booking.getId()), refundFor(booking.getId()));
    }

    /** Restore after validation, without calling payment/refund ports a second time. */
    public void restore(Restoration restoration, String operation) {
        logged(operation, () -> {
            BookingSnapshot target = restoration.target();
            BookingSnapshot expected = restoration.expected();
            Booking booking = target.booking();
            if (target.owner() != this || expected.owner() != this || expected.booking() != booking) {
                throw new CommandException("Snapshots must belong to the same booking and service");
            }
            int id = booking.getId();
            if (refundFor(id).filter(RefundReceipt::isPaid).isPresent()) {
                throw new CommandException("Cannot undo a cancellation: its refund has already been paid");
            }
            if (!snapshot(booking).equals(expected)) {
                throw new CommandException("Cannot restore booking " + id
                        + ": booking, room, payment or cleaning task changed after this command");
            }
            if (!target.payment().equals(expected.payment()) || target.refund().filter(RefundReceipt::isPaid).isPresent()) {
                throw new CommandException("Cannot restore a snapshot that changes a completed financial operation");
            }
            if (target.present() && states.get(target.status()).reservesDates()) {
                requireBookable(booking.getRoom());
                requireNoOverlap(booking.getRoom(), booking.getDateRange(), id);
            }
            booking.transitionTo(new StatusChange(booking, expected.status(), target.status()));
            booking.getRoom().setStatus(target.roomStatus());
            housekeeping.restoreTask(id, target.task());
            payments.remove(id);
            target.payment().ifPresent(value -> payments.put(id, value));
            refunds.remove(id);
            target.refund().ifPresent(value -> refunds.put(id, value));
            if (target.present()) {
                bookings.save(booking);
            } else {
                bookings.deleteById(id);
            }
            publish(booking, expected.present() ? Optional.of(expected.status()) : Optional.empty(),
                    target.present() ? Optional.of(target.status()) : Optional.empty(), operation);
            return null;
        });
    }

    private BookingState state(Booking booking) { return states.get(booking.getStatus()); }

    private void requireCanonicalRoom(Room room) {
        Room stored = rooms.findByNumber(room.getNumber()).orElseThrow(() ->
                new RoomNotAvailableException("Room not found: " + room.getNumber()));
        if (stored != room) {
            throw new RoomNotAvailableException("Use the existing repository room instance " + room.getNumber());
        }
    }

    private void requireBookable(Room room) {
        if (room.getStatus() == RoomStatus.MAINTENANCE) {
            throw new RoomNotAvailableException("Room " + room.getNumber() + " is under maintenance");
        }
    }

    private void requireNoOverlap(Room room, DateRange dates, int excludedId) {
        boolean overlap = bookings.findAll().stream()
                .filter(other -> other.getId() != excludedId)
                .filter(other -> other.getRoom().getNumber() == room.getNumber())
                .filter(other -> state(other).reservesDates())
                .anyMatch(other -> other.getDateRange().overlaps(dates));
        if (overlap) {
            throw new RoomNotAvailableException("Room " + room.getNumber()
                    + " is not available for overlapping dates");
        }
    }

    private void transition(Booking booking, BookingStatus next, String operation) {
        BookingStatus before = booking.getStatus();
        booking.transitionTo(new StatusChange(booking, before, next));
        publish(booking, Optional.of(before), Optional.of(next), operation);
    }

    private void publish(Booking booking, Optional<BookingStatus> before,
                         Optional<BookingStatus> after, String operation) {
        events.publish(new BookingEvent(booking.getId(), booking.getGuest(),
                booking.getRoom().getNumber(), before, after, operation, clock.instant()));
    }

    private <T> T logged(String operation, Supplier<T> action) {
        try {
            return action.get();
        } catch (RuntimeException failure) {
            audit.record(operation + "_FAILED", failure.getMessage());
            throw failure;
        }
    }
}
