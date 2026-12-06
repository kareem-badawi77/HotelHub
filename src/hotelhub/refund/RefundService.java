package hotelhub.refund;

import hotelhub.domain.Booking;
import hotelhub.domain.MembershipLevel;
import hotelhub.domain.Money;
import hotelhub.exception.RefundFailedException;
import hotelhub.payment.PaymentRecord;
import hotelhub.payment.PaymentRepository;
import hotelhub.payment.PaymentResult;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

// Strategy pattern - Context for refunds
// Picks the refund policy by membership level (from a map, no switch),
// calculates the amount, and pays it back through the SAME provider.
public class RefundService {

    private static final Money ZERO = new Money(BigDecimal.ZERO);

    private final Clock clock;
    private final Map<MembershipLevel, RefundPolicy> policies;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;

    public RefundService(Clock clock, Map<MembershipLevel, RefundPolicy> policies,
                         PaymentRepository paymentRepository,
                         RefundRepository refundRepository) {
        this.clock = Objects.requireNonNull(clock);
        this.policies = Map.copyOf(policies);
        this.paymentRepository = Objects.requireNonNull(paymentRepository);
        this.refundRepository = Objects.requireNonNull(refundRepository);
    }

    // Only calculates, does not pay anything
    public Money calculateRefund(Booking booking) {
        LocalDate today = LocalDate.now(clock);
        long daysBeforeCheckIn = ChronoUnit.DAYS.between(today, booking.getDateRange().getCheckIn());

        RefundPolicy policy = policies.get(booking.getGuest().getMembershipLevel());
        BigDecimal rate = policy.refundRate(daysBeforeCheckIn);

        BigDecimal refund = booking.getTotalPrice().getAmount().multiply(rate);
        return new Money(refund.setScale(2, RoundingMode.HALF_UP));
    }

    // Called when a booking is cancelled.
    // Unpaid booking -> nothing to refund (returns 0.00, nothing saved).
    public Money refund(Booking booking) {
        Optional<PaymentRecord> payment = paymentRepository.findByBookingId(booking.getId());

        if (payment.isEmpty()) {
            return ZERO;
        }

        if (hasPaidRefund(booking.getId())) {
            throw new RefundFailedException("Booking " + booking.getId() + " was already refunded");
        }

        Money amount = calculateRefund(booking);

        // The SDKs reject 0.00, so we only call the provider when there is money to return
        if (amount.getAmount().signum() > 0) {
            PaymentRecord record = payment.get();
            PaymentResult result = record.getGateway().refund(record.getTransactionId(), amount);

            if (!result.isSuccess()) {
                throw new RefundFailedException(result.getMessage());
            }
        }

        refundRepository.save(new RefundRecord(booking.getId(), amount, LocalDate.now(clock)));
        return amount;
    }

    // Used by undo: a cancellation whose refund was paid cannot be undone
    public boolean hasPaidRefund(int bookingId) {
        return refundRepository.findByBookingId(bookingId)
                .map(RefundRecord::isPaidOut)
                .orElse(false);
    }

    public List<RefundRecord> getAllRefunds() {
        return refundRepository.findAll();
    }
}
