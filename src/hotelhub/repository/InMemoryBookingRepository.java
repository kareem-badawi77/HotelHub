package hotelhub.repository;

import hotelhub.domain.Booking;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryBookingRepository
        implements BookingRepository {

    private final Map<Integer, Booking> bookings =
            new LinkedHashMap<>();

    @Override
    public void save(Booking booking) {
        bookings.put(booking.getId(), booking);
    }

    @Override
    public Optional<Booking> findById(int id) {
        return Optional.ofNullable(bookings.get(id));
    }

    @Override
    public List<Booking> findAll() {
        return List.copyOf(bookings.values());
    }

    @Override
    public void deleteById(int id) {
        bookings.remove(id);
    }
}
