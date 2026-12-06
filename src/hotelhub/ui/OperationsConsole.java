package hotelhub.ui;

import hotelhub.command.CancelBookingCommand;
import hotelhub.command.CheckInCommand;
import hotelhub.command.CheckOutCommand;
import hotelhub.command.CreateBookingCommand;
import hotelhub.demo.Section3Scenarios;
import hotelhub.domain.Booking;
import hotelhub.domain.DateRange;
import hotelhub.domain.Email;
import hotelhub.domain.Guest;
import hotelhub.domain.MembershipLevel;
import hotelhub.domain.Money;
import hotelhub.domain.Room;
import hotelhub.exception.RoomNotAvailableException;
import hotelhub.service.OperationsContext;
import java.io.PrintStream;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Scanner;

/** Section 3 console, ready to merge into the team's full role menus. */
public final class OperationsConsole {
    private final OperationsContext context;
    private final Clock clock;
    private final Scanner input;
    private final PrintStream out;
    private final Section3Scenarios scenarios;

    public OperationsConsole(OperationsContext context, Clock clock, Scanner input,
                              PrintStream out, Section3Scenarios scenarios) {
        this.context = context;
        this.clock = clock;
        this.input = input;
        this.out = out;
        this.scenarios = scenarios;
    }

    public void run() {
        out.println("HotelHub - Booking Lifecycle & Operations (Section 3)");
        out.println("Date: " + LocalDate.now(clock));
        out.println("Demo: payments/refunds are simulated; enter a total supplied by Section 2.");
        out.println("The interactive demo uses a fixed refund of 0.00. U3 demonstrates a paid refund.");
        menu("Choose role", Map.of(
                "1", new MenuAction("Receptionist", this::receptionist),
                "2", new MenuAction("Housekeeping", this::housekeeping),
                "3", new MenuAction("Manager", this::manager),
                "4", new MenuAction("Run Section 3 acceptance scenarios", () -> scenarios.printResults(out))));
    }

    private void receptionist() {
        Map<String, MenuAction> actions = new LinkedHashMap<>();
        actions.put("1", new MenuAction("List rooms", this::listRooms));
        actions.put("2", new MenuAction("Create booking", this::createBooking));
        actions.put("3", new MenuAction("Pay booking (simulated)", () -> context.bookings().pay(bookingId())));
        actions.put("4", new MenuAction("Check in", () -> context.history().execute(
                new CheckInCommand(context.bookings(), bookingId()))));
        actions.put("5", new MenuAction("Check out", () -> context.history().execute(
                new CheckOutCommand(context.bookings(), bookingId()))));
        actions.put("6", new MenuAction("Cancel booking", () -> context.history().execute(
                new CancelBookingCommand(context.bookings(), bookingId()))));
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
        menu("Manager - Section 3 operations view", Map.of(
                "1", new MenuAction("List bookings", this::listBookings),
                "2", new MenuAction("List rooms", this::listRooms),
                "3", new MenuAction("Show audit log", this::audit),
                "4", new MenuAction("Run Section 3 acceptance scenarios", () -> scenarios.printResults(out))));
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
        Money price = Money.of(read("Final total from Section 2 (example 174.00)"));
        Booking booking = new Booking.Builder(id, guest, room, new DateRange(checkIn, checkOut))
                .extraBed(yes("Extra bed? y/n"))
                .airportPickup(yes("Airport pickup? y/n"))
                .lateCheckout(yes("Late checkout? y/n"))
                .specialRequests(read("Special requests (blank allowed)"))
                .totalPrice(price).build();
        context.history().execute(new CreateBookingCommand(context.bookings(), booking));
        out.println("Created booking " + id + " with fixed total " + price);
    }

    private boolean yes(String prompt) { return read(prompt).equalsIgnoreCase("y"); }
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
