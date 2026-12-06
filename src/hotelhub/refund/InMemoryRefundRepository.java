package hotelhub.refund;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryRefundRepository implements RefundRepository {

    private final Map<Integer, RefundRecord> refunds = new LinkedHashMap<>();

    @Override
    public void save(RefundRecord refund) {
        refunds.put(refund.getBookingId(), refund);
    }

    @Override
    public Optional<RefundRecord> findByBookingId(int bookingId) {
        return Optional.ofNullable(refunds.get(bookingId));
    }

    @Override
    public List<RefundRecord> findAll() {
        return List.copyOf(refunds.values());
    }
}
