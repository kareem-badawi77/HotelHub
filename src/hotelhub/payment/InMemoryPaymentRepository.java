package hotelhub.payment;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryPaymentRepository implements PaymentRepository {

    private final Map<Integer, PaymentRecord> payments = new LinkedHashMap<>();

    @Override
    public void save(PaymentRecord payment) {
        payments.put(payment.getBookingId(), payment);
    }

    @Override
    public Optional<PaymentRecord> findByBookingId(int bookingId) {
        return Optional.ofNullable(payments.get(bookingId));
    }

    @Override
    public List<PaymentRecord> findAll() {
        return List.copyOf(payments.values());
    }
}
