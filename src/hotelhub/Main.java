package hotelhub;

import com.thirdparty.GlobalPayGateway;
import com.thirdparty.PayFastClient;
import hotelhub.command.CommandHistory;
import hotelhub.demo.Section3Scenarios;
import hotelhub.demo.SimulatedPaymentOperations;
import hotelhub.domain.Money;
import hotelhub.domain.MembershipLevel;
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
import hotelhub.payment.GlobalPayAdapter;
import hotelhub.payment.InMemoryPaymentRepository;
import hotelhub.payment.PayFastAdapter;
import hotelhub.payment.PaymentGateway;
import hotelhub.payment.PaymentRepository;
import hotelhub.payment.PaymentService;
import hotelhub.pricing.PricingService;
import hotelhub.pricing.RamadanOfferPricingStrategy;
import hotelhub.pricing.StandardPricingStrategy;
import hotelhub.refund.FullRefundPolicy;
import hotelhub.refund.InMemoryRefundRepository;
import hotelhub.refund.RefundRepository;
import hotelhub.refund.RefundService;
import hotelhub.refund.StandardRefundPolicy;
import hotelhub.scenario.PricingPaymentScenarios;
import hotelhub.repository.BookingRepository;
import hotelhub.repository.InMemoryBookingRepository;
import hotelhub.repository.InMemoryRoomRepository;
import hotelhub.repository.RoomRepository;
import hotelhub.service.BookingService;
import hotelhub.service.IntegratedPaymentOperations;
import hotelhub.service.MonthlyReportService;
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
import java.io.PrintStream;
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
        Consumer<PrintStream> acceptance = out -> runAcceptance(roomsFile, scenarios, out);
        if (Arrays.asList(args).contains("--acceptance")) {
            acceptance.accept(System.out);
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
        Application application = createProduction(roomsFile, clock,
                (recipient, message) -> System.out.println("[EMAIL] " + recipient + " " + message),
                (recipient, message) -> System.out.println("[SMS] " + recipient + " " + message),
                System.out::println);
        new OperationsConsole(application.operations(), application.pricing(), application.payments(), application.reports(),
                Map.of("1", new StandardPricingStrategy(), "2", new RamadanOfferPricingStrategy()),
                clock, new Scanner(System.in), System.out, acceptance).run();
    }

    private static void runAcceptance(Path roomsFile, Section3Scenarios scenarios, PrintStream out) {
        long failures = PricingPaymentScenarios.printResults(roomsFile, out);
        failures += scenarios.printResults(out);
        if (failures != 0) {
            throw new IllegalStateException(failures + " acceptance scenarios failed");
        }
    }

    public static Application createProduction(Path roomsFile, Clock clock,
                                               MessageSender email, MessageSender sms,
                                               Consumer<String> staffNotifications) throws IOException {
        PaymentRepository paymentRecords = new InMemoryPaymentRepository();
        RefundRepository refundRecords = new InMemoryRefundRepository();
        PaymentGateway payFast = new PayFastAdapter(new PayFastClient(), "merchant-key", "USD");
        PaymentGateway globalPay = new GlobalPayAdapter(new GlobalPayGateway(), "api-token", "USD");
        PaymentService payments = new PaymentService(
                Map.of(payFast.getName(), payFast, globalPay.getName(), globalPay),
                System.getProperty("hotelhub.paymentProvider", payFast.getName()), paymentRecords);
        StandardRefundPolicy standard = new StandardRefundPolicy();
        RefundService refunds = new RefundService(clock, Map.of(
                MembershipLevel.REGULAR, standard,
                MembershipLevel.SILVER, standard,
                MembershipLevel.GOLD, new FullRefundPolicy()), paymentRecords, refundRecords);
        BookingRepository bookings = new InMemoryBookingRepository();
        OperationsContext operations = createApplication(roomsFile, clock,
                new IntegratedPaymentOperations(payments, refunds), email, sms, staffNotifications, bookings);
        return new Application(operations, new PricingService(new StandardPricingStrategy()), payments,
                new MonthlyReportService(bookings, operations.rooms(), refundRecords));
    }

    public record Application(OperationsContext operations, PricingService pricing, PaymentService payments,
                              MonthlyReportService reports) { }

    public static OperationsContext createSimulation(Path roomsFile, Clock clock, Money refund,
                                                      MessageSender email, MessageSender sms,
                                                      Consumer<String> staffNotifications) throws IOException {
        return createApplication(roomsFile, clock, new SimulatedPaymentOperations(refund),
                email, sms, staffNotifications);
    }

    public static OperationsContext createApplication(Path roomsFile, Clock clock,
                                                       PaymentOperations payments,
                                                       MessageSender email, MessageSender sms,
                                                       Consumer<String> staffNotifications) throws IOException {
        return createApplication(roomsFile, clock, payments, email, sms, staffNotifications,
                new InMemoryBookingRepository());
    }

    static OperationsContext createApplication(Path roomsFile, Clock clock, PaymentOperations payments,
                                               MessageSender email, MessageSender sms,
                                               Consumer<String> staffNotifications,
                                               BookingRepository bookings) throws IOException {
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
