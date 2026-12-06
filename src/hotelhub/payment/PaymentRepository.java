package hotelhub.payment;

import java.util.List;
import java.util.Optional;

// Stores successful payments (needed to refund through the same provider)
public interface PaymentRepository {

    void save(PaymentRecord payment);

    Optional<PaymentRecord> findByBookingId(int bookingId);

    List<PaymentRecord> findAll();
}
