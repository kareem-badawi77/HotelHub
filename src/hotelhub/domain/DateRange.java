package hotelhub.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class DateRange {

    private final LocalDate checkIn;
    private final LocalDate checkOut;

    public DateRange(LocalDate checkIn, LocalDate checkOut) {

        if (checkIn == null || checkOut == null ||
                !checkOut.isAfter(checkIn)) {
            throw new IllegalArgumentException(
                    "Invalid booking dates");
        }

        this.checkIn = checkIn;
        this.checkOut = checkOut;
    }

    public LocalDate getCheckIn() {
        return checkIn;
    }

    public LocalDate getCheckOut() {
        return checkOut;
    }

    public long getNights() {
        return ChronoUnit.DAYS.between(checkIn, checkOut);
    }

    public boolean overlaps(DateRange other) {
        return checkIn.isBefore(other.checkOut)
                && other.checkIn.isBefore(checkOut);
    }
}