package hotelhub.payment;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryPaymentRepository implements PaymentRepository {

    private final Map<Integer, PaymentRecord> payments = new LinkedHashMap<>();

    @Override
    public synchronized void save(PaymentRecord payment) {
        if (payments.putIfAbsent(payment.getBookingId(), payment) != null) {
            throw new IllegalStateException("Payment already recorded for booking " + payment.getBookingId());
        }
    }

    @Override
    public synchronized Optional<PaymentRecord> findByBookingId(int bookingId) {
        return Optional.ofNullable(payments.get(bookingId));
    }

    @Override
    public synchronized List<PaymentRecord> findAll() {
        return List.copyOf(payments.values());
    }
}
