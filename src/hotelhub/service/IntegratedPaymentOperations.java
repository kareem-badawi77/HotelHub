
package hotelhub.service;

import hotelhub.domain.Booking;
import hotelhub.domain.Money;
import hotelhub.exception.PaymentDeclinedException;
import hotelhub.exception.PaymentOperationException;
import hotelhub.exception.RefundFailedException;
import hotelhub.payment.PaymentRecord;
import hotelhub.payment.PaymentService;
import hotelhub.refund.RefundService;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class IntegratedPaymentOperations
        implements PaymentOperations {

    private final PaymentService paymentService;
    private final RefundService refundService;

    private final Map<String, PaymentReceipt> payments =
            new HashMap<>();

    private final Map<String, RefundReceipt> refunds =
            new HashMap<>();

    public IntegratedPaymentOperations(
            PaymentService paymentService,
            RefundService refundService) {

        this.paymentService =
                Objects.requireNonNull(paymentService);

        this.refundService =
                Objects.requireNonNull(refundService);
    }

    @Override
    public PaymentReceipt pay(
            Booking booking,
            String operationKey) {

        return payments.computeIfAbsent(operationKey, key -> {

            try {
                PaymentRecord record =
                        paymentService.pay(booking);

                return new PaymentReceipt(
                        record.getGateway().getName(),
                        record.getTransactionId(),
                        record.getAmount()
                );

            } catch (PaymentDeclinedException e) {
                throw new PaymentOperationException(
                        e.getMessage(), e
                );
            }
        });
    }

    @Override
    public RefundReceipt refund(
            Booking booking,
            PaymentReceipt payment,
            LocalDate cancellationDate,
            String operationKey) {

        PaymentRecord original = paymentService.findPayment(booking.getId())
                .orElseThrow(() -> new PaymentOperationException("Original payment not found"));
        PaymentReceipt recorded = new PaymentReceipt(original.getGateway().getName(),
                original.getTransactionId(), original.getAmount());
        if (!recorded.equals(payment)) {
            throw new PaymentOperationException("Original payment does not match receipt");
        }
        RefundReceipt previous = refunds.get(operationKey);
        if (previous != null) {
            return previous;
        }
        try {
            Money amount = refundService.refund(booking, cancellationDate);
            RefundReceipt receipt = new RefundReceipt(payment.providerId(),
                    amount.getAmount().signum() > 0 ? payment.transactionId() : "", amount);
            // A new cancellation must evaluate its own date after undoing a zero refund.
            if (receipt.isPaid()) {
                refunds.put(operationKey, receipt);
            }
            return receipt;
        } catch (RefundFailedException failure) {
            throw new PaymentOperationException(failure.getMessage(), failure);
        }
    }
}
