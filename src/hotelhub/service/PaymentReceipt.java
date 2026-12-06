package hotelhub.service;

import hotelhub.domain.Money;
import java.util.Objects;

public record PaymentReceipt(String providerId, String transactionId, Money amount) {
    public PaymentReceipt {
        if (providerId == null || providerId.isBlank()
                || transactionId == null || transactionId.isBlank()) {
            throw new IllegalArgumentException("Payment provider and transaction are required");
        }
        Objects.requireNonNull(amount, "Payment amount is required");
        if (amount.getAmount().signum() <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive");
        }
    }
}
