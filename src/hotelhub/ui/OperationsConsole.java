package hotelhub.ui;

import hotelhub.command.CancelBookingCommand;
import hotelhub.command.CheckInCommand;
import hotelhub.command.CheckOutCommand;
import hotelhub.command.CreateBookingCommand;
import hotelhub.domain.Booking;
import hotelhub.domain.DateRange;
import hotelhub.domain.Email;
import hotelhub.domain.Guest;
import hotelhub.domain.MembershipLevel;
import hotelhub.domain.Money;
import hotelhub.domain.Room;
import hotelhub.exception.RoomNotAvailableException;
import hotelhub.payment.PaymentService;
import hotelhub.pricing.PricingService;
import hotelhub.pricing.PricingStrategy;
import hotelhub.service.MonthlyReportService;
import hotelhub.service.OperationsContext;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Scanner;
import java.util.function.Consumer;
import static java.nio.file.StandardOpenOption.CREATE_NEW;
import static java.nio.file.StandardOpenOption.WRITE;

public final class OperationsConsole {
    private final OperationsContext context;
    private final PricingService pricing;
    private final PaymentService payments;
    private final MonthlyReportService reports;
    private final Map<String, PricingStrategy> pricingPolicies;
    private final Clock clock;
    private final Scanner input;
    private final PrintStream out;
    private final Consumer<PrintStream> acceptance;

    public OperationsConsole(OperationsContext context, PricingService pricing,
                              PaymentService payments, MonthlyReportService reports,
                              Map<String, PricingStrategy> pricingPolicies,
                              Clock clock, Scanner input,
                              PrintStream out, Consumer<PrintStream> acceptance) {
        this.context = context;
        this.pricing = pricing;
        this.payments = payments;
        this.reports = reports;
        this.pricingPolicies = Map.copyOf(pricingPolicies);
        this.clock = clock;
        this.input = input;
        this.out = out;
        this.acceptance = acceptance;
    }

    public void run() {
        out.println("HotelHub - Booking Lifecycle & Operations");
        out.println("Date: " + LocalDate.now(clock));
        menu("Choose role", Map.of(
                "1", new MenuAction("Receptionist", this::receptionist),
                "2", new MenuAction("Housekeeping", this::housekeeping),
                "3", new MenuAction("Manager", this::manager),
                "4", new MenuAction("Run acceptance scenarios", () -> acceptance.accept(out))));
    }

    private void receptionist() {
        Map<String, MenuAction> actions = new LinkedHashMap<>();
        actions.put("1", new MenuAction("List rooms", this::listRooms));
        actions.put("2", new MenuAction("Create booking", this::createBooking));
        actions.put("3", new MenuAction("Pay booking", this::payBooking));
        actions.put("4", new MenuAction("Check in", () -> context.history().execute(
                new CheckInCommand(context.bookings(), bookingId()))));
        actions.put("5", new MenuAction("Check out", () -> context.history().execute(
                new CheckOutCommand(context.bookings(), bookingId()))));
        actions.put("6", new MenuAction("Cancel booking", this::cancelBooking));
        actions.put("7", new MenuAction("Mark no-show", () -> context.bookings().markNoShow(bookingId())));
        actions.put("8", new MenuAction("Undo", () -> context.history().undo()));
        actions.put("9", new MenuAction("Redo", () -> context.history().redo()));
        actions.put("10", new MenuAction("List bookings", this::listBookings));
        actions.put("11", new MenuAction("Show audit log", this::audit));
        menu("Receptionist", actions);
    }

    private void housekeeping() {
        menu("Housekeeping", Map.of(
                "1", new MenuAction("List tasks", this::listTasks),
                "2", new MenuAction("Complete task", () -> context.housekeeping().markCleaned(
                        Integer.parseInt(read("Task/booking ID")))),
                "3", new MenuAction("List rooms", this::listRooms)));
    }

    private void manager() {
        menu("Manager", Map.of(
                "1", new MenuAction("List bookings", this::listBookings),
                "2", new MenuAction("List rooms", this::listRooms),
                "3", new MenuAction("Show audit log", this::audit),
                "4", new MenuAction("Run acceptance scenarios", () -> acceptance.accept(out)),
                "5", new MenuAction("Switch pricing policy", this::switchPricing),
                "6", new MenuAction("Switch payment provider", this::switchProvider),
                "7", new MenuAction("Monthly occupancy and revenue", this::monthlyReport)));
    }

    private void monthlyReport() {
        YearMonth month = YearMonth.parse(read("Report month YYYY-MM"));
        String report = reports.render(month);
        out.print(report);
        String destination = read("Export file path (blank to skip)");
        if (!destination.isEmpty()) {
            Path file = Path.of(destination);
            try {
                Files.writeString(file, report, CREATE_NEW, WRITE);
                out.println("Exported to " + file.toAbsolutePath());
            } catch (IOException failure) {
                throw new UncheckedIOException("Could not export report to " + file, failure);
            }
        }
    }

    private void switchPricing() {
        out.println("Active pricing policy is " + pricing.getStrategy().getName());
        PricingStrategy selected = pricingPolicies.get(read("Enter 1 for Standard or 2 for Ramadan Offer"));
        if (selected == null) {
            throw new IllegalArgumentException("Unknown pricing policy");
        }
        pricing.setStrategy(selected);
        out.println("Active pricing policy is " + selected.getName());
    }

    private void switchProvider() {
        out.println("Active payment provider is " + payments.getActiveProviderName());
        payments.switchProvider(read("Provider (PayFast or GlobalPay)"));
        out.println("Active payment provider is " + payments.getActiveProviderName());
    }

    private void payBooking() {
        var receipt = context.bookings().pay(bookingId());
        out.println("Paid " + receipt.amount() + " via " + receipt.providerId());
    }

    private void cancelBooking() {
        int id = bookingId();
        context.history().execute(new CancelBookingCommand(context.bookings(), id));
        out.println("Cancelled booking " + id + context.bookings().refundFor(id)
                .map(receipt -> " | refund " + receipt.amount() + " via " + receipt.providerId())
                .orElse(" | no payment to refund"));
    }

    private void createBooking() {
        int id = Integer.parseInt(read("Booking ID"));
        int roomNumber = Integer.parseInt(read("Room number"));
        Room room = context.rooms().findByNumber(roomNumber).orElseThrow(() ->
                new RoomNotAvailableException("Room not found: " + roomNumber));
        String name = read("Guest name");
        Email email = new Email(read("Email"));
        String phone = read("Phone (blank allowed)");
        MembershipLevel membership = MembershipLevel.valueOf(read("Membership REGULAR/SILVER/GOLD").toUpperCase());
        Guest guest = new Guest(name, email, phone, membership);
        LocalDate checkIn = LocalDate.parse(read("Check-in YYYY-MM-DD"));
        LocalDate checkOut = LocalDate.parse(read("Check-out YYYY-MM-DD"));
        DateRange dates = new DateRange(checkIn, checkOut);
        boolean extraBed = yes("Extra bed? y/n");
        boolean airportPickup = yes("Airport pickup? y/n");
        boolean lateCheckout = yes("Late checkout? y/n");
        Money price = pricing.calculateTotal(guest, room, dates, extraBed, airportPickup, lateCheckout);
        Booking booking = new Booking.Builder(id, guest, room, dates)
                .extraBed(extraBed)
                .airportPickup(airportPickup)
                .lateCheckout(lateCheckout)
                .specialRequests(read("Special requests (blank allowed)"))
                .totalPrice(price).build();
        context.history().execute(new CreateBookingCommand(context.bookings(), booking));
        out.println("Created booking " + id + " with fixed total " + price);
    }

    private boolean yes(String prompt) {
        while (true) {
            String answer = read(prompt);
            if (answer.equalsIgnoreCase("y") || answer.equalsIgnoreCase("yes")) {
                return true;
            }
            if (answer.equalsIgnoreCase("n") || answer.equalsIgnoreCase("no")) {
                return false;
            }
            out.println("Enter yes or no (y/n).");
        }
    }
    private int bookingId() { return Integer.parseInt(read("Booking ID")); }

    private String read(String prompt) {
        out.print(prompt + ": ");
        if (!input.hasNextLine()) { throw new IllegalArgumentException("Input ended"); }
        return input.nextLine().trim();
    }

    private void listRooms() {
        context.rooms().findAll().forEach(room -> out.println(room.getNumber()
                + " " + room.getType() + " " + room.getStatus()));
    }

    private void listBookings() {
        context.bookings().bookings().forEach(booking -> out.println("Booking " + booking.getId()
                + " | " + booking.getGuest().getName() + " | room " + booking.getRoom().getNumber()
                + " | " + booking.getDateRange().getCheckIn() + " to " + booking.getDateRange().getCheckOut()
                + " | " + booking.getStatus() + " | " + booking.getTotalPrice()));
    }

    private void listTasks() {
        context.housekeeping().tasks().forEach(task -> out.println("Task " + task.bookingId()
                + " | room " + task.roomNumber() + " | completed=" + task.completed()));
    }

    private void audit() {
        context.audit().entries().forEach(entry -> out.println(entry.occurredAt()
                + " " + entry.action() + " " + entry.details()));
    }

    private void menu(String title, Map<String, MenuAction> actions) {
        while (true) {
            out.println("\n" + title);
            actions.entrySet().stream().sorted(Map.Entry.comparingByKey(
                    java.util.Comparator.comparingInt(Integer::parseInt)))
                    .forEach(entry -> out.println(entry.getKey() + ". " + entry.getValue().label()));
            out.println("0. Back / Exit");
            if (!input.hasNextLine()) { return; }
            String choice = input.nextLine().trim();
            if (choice.equals("0")) { return; }
            MenuAction action = actions.get(choice);
            if (action == null) {
                out.println("Choose an option shown above.");
                continue;
            }
            try {
                action.execute().run();
            } catch (RuntimeException failure) {
                out.println("Operation rejected: " + failure.getMessage());
            }
        }
    }

    private record MenuAction(String label, Runnable execute) { }
}
