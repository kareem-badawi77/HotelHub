package hotelhub.demo;

import hotelhub.domain.Booking;
import hotelhub.domain.Money;
import hotelhub.service.PaymentOperations;
import hotelhub.service.PaymentReceipt;
import hotelhub.service.RefundReceipt;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Section 3 demo only. The refund is preconfigured, never calculated here. */
public final class SimulatedPaymentOperations implements PaymentOperations {
    private final Money configuredRefund;
    private final Map<String, PaymentReceipt> payments = new HashMap<>();
    private final Map<String, RefundReceipt> refunds = new HashMap<>();

    public SimulatedPaymentOperations(Money configuredRefund) {
        this.configuredRefund = Objects.requireNonNull(configuredRefund);
    }

    @Override public PaymentReceipt pay(Booking booking, String operationKey) {
        return payments.computeIfAbsent(operationKey, key ->
                new PaymentReceipt("SIMULATED", "sim-pay-" + key, booking.getTotalPrice()));
    }

    @Override public RefundReceipt refund(Booking booking, PaymentReceipt payment,
                                          LocalDate date, String operationKey) {
        return refunds.computeIfAbsent(operationKey, key -> new RefundReceipt(
                payment.providerId(), "sim-refund-" + key, configuredRefund));
    }
}
