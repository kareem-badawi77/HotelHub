package hotelhub;

import hotelhub.command.CommandHistory;
import hotelhub.demo.Section3Scenarios;
import hotelhub.demo.SimulatedPaymentOperations;
import hotelhub.domain.Money;
import hotelhub.factory.DoubleRoomFactory;
import hotelhub.factory.RoomLoader;
import hotelhub.factory.SingleRoomFactory;
import hotelhub.factory.SuiteRoomFactory;
import hotelhub.housekeeping.HousekeepingService;
import hotelhub.notification.AuditLog;
import hotelhub.notification.BookingEvents;
import hotelhub.notification.EmailObserver;
import hotelhub.notification.HousekeepingObserver;
import hotelhub.notification.MessageSender;
import hotelhub.notification.SmsObserver;
import hotelhub.repository.BookingRepository;
import hotelhub.repository.InMemoryBookingRepository;
import hotelhub.repository.InMemoryRoomRepository;
import hotelhub.repository.RoomRepository;
import hotelhub.service.BookingService;
import hotelhub.service.OperationsContext;
import hotelhub.service.PaymentOperations;
import hotelhub.state.BookingStates;
import hotelhub.state.CancelledState;
import hotelhub.state.CheckedInState;
import hotelhub.state.CheckedOutState;
import hotelhub.state.ConfirmedState;
import hotelhub.state.NoShowState;
import hotelhub.state.PendingState;
import hotelhub.ui.OperationsConsole;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.function.Consumer;

/** Composition root: all concrete infrastructure is created here. */
public final class Main {
    private Main() { }

    public static void main(String[] args) throws IOException {
        Path roomsFile = Path.of(System.getProperty("hotelhub.rooms", "rooms.txt"));
        Section3Scenarios scenarios = new Section3Scenarios(roomsFile);
        if (Arrays.asList(args).contains("--acceptance")) {
            long failures = scenarios.printResults(System.out);
            if (failures != 0) {
                throw new IllegalStateException(failures + " acceptance scenarios failed");
            }
            return;
        }
        ZoneId zone = ZoneId.of("Asia/Hebron");
        Clock clock = Clock.system(zone);
        List<String> arguments = Arrays.asList(args);
        int dateOption = arguments.indexOf("--date");
        if (dateOption >= 0) {
            if (dateOption + 1 >= args.length) {
                throw new IllegalArgumentException("Usage: --date YYYY-MM-DD");
            }
            clock = Clock.fixed(LocalDate.parse(args[dateOption + 1])
                    .atStartOfDay(zone).toInstant(), zone);
        }
        OperationsContext context = createSimulation(roomsFile, clock, Money.of("0.00"),
                (recipient, message) -> System.out.println("[EMAIL] " + recipient + " " + message),
                (recipient, message) -> System.out.println("[SMS] " + recipient + " " + message),
                System.out::println);
        new OperationsConsole(context, clock, new Scanner(System.in), System.out, scenarios).run();
    }

    public static OperationsContext createSimulation(Path roomsFile, Clock clock, Money refund,
                                                      MessageSender email, MessageSender sms,
                                                      Consumer<String> staffNotifications) throws IOException {
        return createApplication(roomsFile, clock, new SimulatedPaymentOperations(refund),
                email, sms, staffNotifications);
    }

    /** Section 2 integration: pass its implementation of PaymentOperations here. */
    public static OperationsContext createApplication(Path roomsFile, Clock clock,
                                                       PaymentOperations payments,
                                                       MessageSender email, MessageSender sms,
                                                       Consumer<String> staffNotifications) throws IOException {
        BookingRepository bookings = new InMemoryBookingRepository();
        RoomRepository rooms = new InMemoryRoomRepository();
        RoomLoader loader = new RoomLoader(Map.of("SINGLE", new SingleRoomFactory(),
                "DOUBLE", new DoubleRoomFactory(), "SUITE", new SuiteRoomFactory()));
        loader.loadRooms(roomsFile.toString()).forEach(rooms::save);
        AuditLog audit = new AuditLog(clock);
        HousekeepingService housekeeping = new HousekeepingService(rooms, clock, audit);
        BookingStates states = new BookingStates(List.of(new PendingState(), new ConfirmedState(),
                new CheckedInState(), new CheckedOutState(), new CancelledState(), new NoShowState()));
        BookingEvents events = new BookingEvents(List.of(audit,
                new EmailObserver(email), new SmsObserver(sms),
                new HousekeepingObserver(staffNotifications)), audit);
        BookingService service = new BookingService(bookings, rooms, states, payments,
                housekeeping, events, audit, clock);
        return new OperationsContext(service, housekeeping, new CommandHistory(audit), rooms, audit);
    }
}
