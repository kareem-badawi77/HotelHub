package hotelhub.service;

import hotelhub.domain.Booking;
import hotelhub.domain.BookingStatus;
import hotelhub.domain.DateRange;
import hotelhub.domain.Money;
import hotelhub.refund.RefundRecord;
import hotelhub.refund.RefundRepository;
import hotelhub.repository.BookingRepository;
import hotelhub.repository.RoomRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class MonthlyReportService {
    private static final Set<BookingStatus> REVENUE_STATUSES = Set.of(
            BookingStatus.CONFIRMED, BookingStatus.CHECKED_IN, BookingStatus.CHECKED_OUT);

    private final BookingRepository bookings;
    private final RoomRepository rooms;
    private final RefundRepository refunds;

    public MonthlyReportService(BookingRepository bookings, RoomRepository rooms, RefundRepository refunds) {
        this.bookings = bookings;
        this.rooms = rooms;
        this.refunds = refunds;
    }

    public String render(YearMonth month) {
        LocalDate start = month.atDay(1);
        LocalDate end = month.atEndOfMonth();
        long capacity = (long) rooms.findAll().size() * month.lengthOfMonth();
        Map<Integer, Set<LocalDate>> nightsByRoom = new HashMap<>();
        Money revenue = Money.of("0.00");
        for (Booking booking : bookings.findAll()) {
            DateRange stay = booking.getDateRange();
            boolean earnsRevenue = REVENUE_STATUSES.contains(booking.getStatus());
            if (earnsRevenue || booking.getStatus() == BookingStatus.PENDING) {
                LocalDate firstNight = stay.getCheckIn().isAfter(start) ? stay.getCheckIn() : start;
                for (LocalDate night = firstNight; !night.isAfter(end) && night.isBefore(stay.getCheckOut());
                     night = night.plusDays(1)) {
                    nightsByRoom.computeIfAbsent(booking.getRoom().getNumber(), number -> new HashSet<>()).add(night);
                }
            }
            if (earnsRevenue && YearMonth.from(stay.getCheckIn()).equals(month)) {
                revenue = revenue.add(booking.getTotalPrice());
            }
        }
        long bookedNights = nightsByRoom.values().stream().mapToLong(Set::size).sum();
        Money returned = refunds.findAll().stream()
                .filter(refund -> YearMonth.from(refund.getDate()).equals(month))
                .map(RefundRecord::getAmount)
                .reduce(Money.of("0.00"), Money::add);
        BigDecimal occupancy = capacity == 0 ? BigDecimal.ZERO.setScale(2)
                : BigDecimal.valueOf(bookedNights).movePointRight(2)
                        .divide(BigDecimal.valueOf(capacity), 2, RoundingMode.HALF_UP);
        return """
                Monthly report for %s
                Booked room-nights: %d / %d
                Occupancy: %s%%
                Booking totals (check-in month): %s
                Refunds (cancellation month): %s
                Net revenue: %s
                """.formatted(month, bookedNights, capacity, occupancy.toPlainString(),
                revenue, returned, revenue.subtract(returned));
    }
}
