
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

public class RefundService {

    private static final Money ZERO =
            new Money(BigDecimal.ZERO);

    private final Clock clock;
    private final Map<MembershipLevel, RefundPolicy> policies;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;

    public RefundService(
            Clock clock,
            Map<MembershipLevel, RefundPolicy> policies,
            PaymentRepository paymentRepository,
            RefundRepository refundRepository) {

        this.clock = Objects.requireNonNull(clock);
        this.policies = Map.copyOf(policies);
        this.paymentRepository =
                Objects.requireNonNull(paymentRepository);
        this.refundRepository =
                Objects.requireNonNull(refundRepository);
    }

    public Money calculateRefund(Booking booking) {
        return calculateRefund(booking, LocalDate.now(clock));
    }

    public Money calculateRefund(
            Booking booking,
            LocalDate cancellationDate) {

        Objects.requireNonNull(booking);
        Objects.requireNonNull(cancellationDate);

        long daysBeforeCheckIn = ChronoUnit.DAYS.between(
                cancellationDate,
                booking.getDateRange().getCheckIn()
        );

        RefundPolicy policy = policies.get(
                booking.getGuest().getMembershipLevel()
        );

        BigDecimal rate =
                policy.refundRate(daysBeforeCheckIn);

        BigDecimal refund = booking.getTotalPrice()
                .getAmount()
                .multiply(rate);

        return new Money(
                refund.setScale(2, RoundingMode.HALF_UP)
        );
    }

    public Money refund(Booking booking) {
        return refund(booking, LocalDate.now(clock));
    }

    public Money refund(
            Booking booking,
            LocalDate cancellationDate) {

        Objects.requireNonNull(booking);
        Objects.requireNonNull(cancellationDate);

        Optional<PaymentRecord> payment =
                paymentRepository.findByBookingId(
                        booking.getId()
                );

        if (payment.isEmpty()) {
            return ZERO;
        }

        if (hasPaidRefund(booking.getId())) {
            throw new RefundFailedException(
                    "Booking " + booking.getId()
                            + " was already refunded"
            );
        }

        Money amount =
                calculateRefund(booking, cancellationDate);
        PaymentRecord record = payment.get();
        if (amount.getAmount().compareTo(record.getAmount().getAmount()) > 0) {
            throw new RefundFailedException("Refund exceeds the original payment");
        }

        if (amount.getAmount().signum() > 0) {


            PaymentResult result =
                    record.getGateway().refund(
                            record.getTransactionId(),
                            amount
                    );

            if (!result.isSuccess()) {
                throw new RefundFailedException(
                        result.getMessage()
                );
            }
        }

        refundRepository.save(
                new RefundRecord(
                        booking.getId(),
                        amount,
                        cancellationDate
                )
        );

        return amount;
    }

    public boolean hasPaidRefund(int bookingId) {
        return refundRepository.findByBookingId(bookingId)
                .map(RefundRecord::isPaidOut)
                .orElse(false);
    }

    public List<RefundRecord> getAllRefunds() {
        return refundRepository.findAll();
    }
}
