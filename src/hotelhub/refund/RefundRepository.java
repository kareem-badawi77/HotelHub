package hotelhub.refund;

import java.util.List;
import java.util.Optional;

public interface RefundRepository {

    void save(RefundRecord refund);

    Optional<RefundRecord> findByBookingId(int bookingId);

    List<RefundRecord> findAll();
}
