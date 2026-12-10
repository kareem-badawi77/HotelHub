package hotelhub.service;

import hotelhub.domain.Money;
import java.util.Objects;

/** A positive amount means the provider has actually paid the refund. */
public record RefundReceipt(String providerId, String transactionId, Money amount) {
    public RefundReceipt {
        if (providerId == null || providerId.isBlank()) {
            throw new IllegalArgumentException("Refund provider is required");
        }
        Objects.requireNonNull(amount, "Refund amount is required");
        if (amount.getAmount().signum() < 0) {
            throw new IllegalArgumentException("Refund cannot be negative");
        }
        if (amount.getAmount().signum() > 0
                && (transactionId == null || transactionId.isBlank())) {
            throw new IllegalArgumentException("A paid refund needs a transaction ID");
        }
        transactionId = transactionId == null ? "" : transactionId;
    }

    public boolean isPaid() { return amount.getAmount().signum() > 0; }
}
