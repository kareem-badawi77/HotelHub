package hotelhub.payment;

import hotelhub.domain.Booking;
import hotelhub.domain.BookingStatus;
import hotelhub.domain.Money;
import hotelhub.exception.PaymentDeclinedException;
import hotelhub.exception.PaymentOperationException;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

// Uses the active PaymentGateway. The provider is chosen by name from a map
// (configuration), so there is no if/switch on the provider type.
public class PaymentService {

    private final Map<String, PaymentGateway> gateways;
    private final PaymentRepository paymentRepository;
    private volatile PaymentGateway activeGateway;

    public PaymentService(Map<String, PaymentGateway> gateways, String activeProvider,
                          PaymentRepository paymentRepository) {
        this.gateways = Map.copyOf(gateways);
        this.paymentRepository = Objects.requireNonNull(paymentRepository);
        switchProvider(activeProvider);
    }

    // The manager can switch the provider at runtime
    public void switchProvider(String providerName) {
        PaymentGateway gateway = gateways.get(providerName);

        if (gateway == null) {
            throw new IllegalArgumentException("Unknown payment provider: " + providerName);
        }

        this.activeGateway = gateway;
    }

    public String getActiveProviderName() {
        return activeGateway.getName();
    }

    // Charges the booking total with the active provider.
    // Throws PaymentDeclinedException if the provider declines,
    // so the caller (booking state) keeps the booking PENDING.
    public PaymentRecord pay(Booking booking) {
        // Serialize lookup, charge and save even when two services share the repository.
        synchronized (paymentRepository) {
            int bookingId = booking.getId();
            Money amount = booking.getTotalPrice();
            Optional<PaymentRecord> existing = paymentRepository.findByBookingId(bookingId);
            if (existing.isPresent()) {
                PaymentRecord record = existing.get();
                if (!record.getAmount().equals(amount)) {
                    throw new PaymentOperationException("Booking " + bookingId
                            + " already has a payment for a different total");
                }
                return record;
            }
            if (booking.getStatus() != BookingStatus.PENDING) {
                throw new PaymentOperationException("Cannot charge booking " + bookingId
                        + " in state " + booking.getStatus());
            }
            PaymentGateway gateway = activeGateway;
            PaymentResult result = gateway.charge("BOOKING-" + bookingId, amount);
            if (!result.isSuccess()) {
                throw new PaymentDeclinedException(result.getMessage());
            }
            PaymentRecord record = new PaymentRecord(bookingId, gateway, result.getTransactionId(), amount);
            paymentRepository.save(record);
            return record;
        }
    }

    public boolean isPaid(int bookingId) {
        return paymentRepository.findByBookingId(bookingId).isPresent();
    }

    public Optional<PaymentRecord> findPayment(int bookingId) {
        return paymentRepository.findByBookingId(bookingId);
    }
}
