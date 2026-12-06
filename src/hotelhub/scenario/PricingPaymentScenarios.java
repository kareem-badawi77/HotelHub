package hotelhub.scenario;

import com.thirdparty.GlobalPayGateway;
import com.thirdparty.PayFastClient;
import hotelhub.domain.Booking;
import hotelhub.domain.DateRange;
import hotelhub.domain.DoubleRoom;
import hotelhub.domain.Email;
import hotelhub.domain.Guest;
import hotelhub.domain.MembershipLevel;
import hotelhub.domain.Money;
import hotelhub.domain.Room;
import hotelhub.domain.RoomStatus;
import hotelhub.domain.SingleRoom;
import hotelhub.domain.SuiteRoom;
import hotelhub.exception.PaymentDeclinedException;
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
import hotelhub.refund.RefundPolicy;
import hotelhub.refund.RefundService;
import hotelhub.refund.StandardRefundPolicy;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

// Acceptance scenarios of Section 2: P1-P5, Y1-Y3, R1-R5
// Booking status changes (CONFIRMED / CANCELLED) belong to Section 3 (State pattern),
// so here we only check the price, the payment result and the refund amount.
public class PricingPaymentScenarios {

    private static final int YEAR = 2027;

    private static final String PAYFAST = "PayFast";
    private static final String GLOBALPAY = "GlobalPay";

    private static int nextId = 1;
    private static int passed = 0;
    private static int total = 0;

    private static final Guest REGULAR = new Guest("Ahmad", new Email("ahmad@mail.com"), null, MembershipLevel.REGULAR);
    private static final Guest SILVER = new Guest("Sara", new Email("sara@mail.com"), "0599000000", MembershipLevel.SILVER);
    private static final Guest GOLD = new Guest("Omar", new Email("omar@mail.com"), "0599111111", MembershipLevel.GOLD);

    public static void main(String[] args) {
        runPricingScenarios();
        runPaymentScenarios();
        runRefundScenarios();

        System.out.println();
        System.out.println("Result: " + passed + " / " + total + " scenarios passed");
    }

    // ---------------- Pricing ----------------

    private static void runPricingScenarios() {
        System.out.println("=== Pricing ===");
        PricingService pricing = new PricingService(new StandardPricingStrategy());

        Booking p1 = createP1(pricing);
        check("P1", "174.00", p1.getTotalPrice());

        Booking p2 = createBooking(pricing, SILVER, doubleRoom(), date(11, 5), 2, true, false, false);
        check("P2", "231.42", p2.getTotalPrice());

        Booking p3 = createP3(pricing);
        check("P3", "1702.56", p3.getTotalPrice());

        pricing.setStrategy(new RamadanOfferPricingStrategy());
        Booking p4 = createBooking(pricing, REGULAR, doubleRoom(), date(2, 15), 3, false, false, false);
        check("P4", "266.22", p4.getTotalPrice());

        // P5: P2 was created under Standard, policy is now Ramadan -> price must not change
        check("P5", "231.42", p2.getTotalPrice());
    }

    // ---------------- Payments ----------------

    private static void runPaymentScenarios() {
        System.out.println("=== Payments ===");
        PricingService pricing = new PricingService(new StandardPricingStrategy());
        PaymentService payments = paymentService(PAYFAST, new InMemoryPaymentRepository());

        // Y1
        Booking p1 = createP1(pricing);
        payments.pay(p1);
        check("Y1", "paid", payments.isPaid(p1.getId()) ? "paid" : "not paid");

        // Y2
        Booking y2 = createBooking(pricing, REGULAR, suite(), date(11, 1), 20, false, false, false);
        check("Y2 total", "3784.50", y2.getTotalPrice());

        payments.switchProvider(GLOBALPAY);
        String y2Result;
        try {
            payments.pay(y2);
            y2Result = "paid";
        } catch (PaymentDeclinedException e) {
            System.out.println("   message: " + e.getMessage());
            y2Result = "declined";
        }
        check("Y2", "declined", y2Result);
        check("Y2 unpaid", "not paid", payments.isPaid(y2.getId()) ? "paid" : "not paid");

        // Y3
        payments.switchProvider(PAYFAST);
        payments.pay(y2);
        check("Y3", "paid", payments.isPaid(y2.getId()) ? "paid" : "not paid");
    }

    // ---------------- Refunds ----------------

    private static void runRefundScenarios() {
        System.out.println("=== Refunds ===");
        PricingService pricing = new PricingService(new StandardPricingStrategy());

        check("R1", "174.00", cancelPaidBooking(createP1(pricing), date(3, 1)));
        check("R2", "87.00", cancelPaidBooking(createP1(pricing), date(3, 6)));
        check("R3", "0.00", cancelPaidBooking(createP1(pricing), date(3, 9)));
        check("R4", "1702.56", cancelPaidBooking(createP3(pricing), date(6, 30)));

        // R5: unpaid booking -> nothing to refund
        PaymentRepository paymentRepo = new InMemoryPaymentRepository();
        RefundService refunds = refundService(date(3, 1), paymentRepo);
        Booking pending = createBooking(pricing, REGULAR, single(), date(3, 10), 3, false, false, false);
        check("R5", "0.00", refunds.refund(pending));
    }

    // Pays the booking (with PayFast), then cancels it on cancelDate
    private static Money cancelPaidBooking(Booking booking, LocalDate cancelDate) {
        PaymentRepository paymentRepo = new InMemoryPaymentRepository();
        PaymentService payments = paymentService(PAYFAST, paymentRepo);
        RefundService refunds = refundService(cancelDate, paymentRepo);

        payments.pay(booking);
        return refunds.refund(booking);
    }

    private static Booking createP1(PricingService pricing) {
        return createBooking(pricing, REGULAR, single(), date(3, 10), 3, false, false, false);
    }

    private static Booking createP3(PricingService pricing) {
        return createBooking(pricing, GOLD, suite(), date(7, 1), 8, false, true, true);
    }

    // ---------------- Helpers (wiring, like Main will do) ----------------

    private static PaymentService paymentService(String provider, PaymentRepository repo) {
        Map<String, PaymentGateway> gateways = Map.of(
                PAYFAST, new PayFastAdapter(new PayFastClient(), "merchant-key", "USD"),
                GLOBALPAY, new GlobalPayAdapter(new GlobalPayGateway(), "api-token", "USD")
        );
        return new PaymentService(gateways, provider, repo);
    }

    private static RefundService refundService(LocalDate today, PaymentRepository paymentRepo) {
        Clock clock = Clock.fixed(today.atStartOfDay(ZoneId.systemDefault()).toInstant(),
                ZoneId.systemDefault());

        Map<MembershipLevel, RefundPolicy> policies = Map.of(
                MembershipLevel.REGULAR, new StandardRefundPolicy(),
                MembershipLevel.SILVER, new StandardRefundPolicy(),
                MembershipLevel.GOLD, new FullRefundPolicy()
        );
        return new RefundService(clock, policies, paymentRepo, new InMemoryRefundRepository());
    }

    private static Booking createBooking(PricingService pricing, Guest guest, Room room,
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

    private static Room single() {
        return new SingleRoom(101, RoomStatus.AVAILABLE);
    }

    private static Room doubleRoom() {
        return new DoubleRoom(201, RoomStatus.AVAILABLE);
    }

    private static Room suite() {
        return new SuiteRoom(301, RoomStatus.AVAILABLE);
    }

    private static LocalDate date(int month, int day) {
        return LocalDate.of(YEAR, month, day);
    }

    private static void check(String name, String expected, Money actual) {
        check(name, expected, actual.getAmount().toPlainString());
    }

    private static void check(String name, String expected, String actual) {
        total++;
        boolean ok = expected.equals(actual);
        if (ok) {
            passed++;
        }
        System.out.printf("%-10s expected: %-10s actual: %-10s %s%n",
                name, expected, actual, ok ? "PASS" : "FAIL");
    }
}
