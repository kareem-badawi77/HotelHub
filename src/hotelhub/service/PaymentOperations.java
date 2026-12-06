package hotelhub.service;

import hotelhub.domain.Booking;
import java.time.LocalDate;

/**
 * Proposed integration port for Section 2. Implement with payment adapters and
 * refund strategies. Honor the stable idempotency key. Throw
 * PaymentOperationException on a decline/failure; never return a false success.
 */
public interface PaymentOperations {
    PaymentReceipt pay(Booking booking, String operationKey);

    /** Use payment.providerId(), even if the configured provider has changed. */
    RefundReceipt refund(Booking booking, PaymentReceipt payment,
                         LocalDate cancellationDate, String operationKey);
}
