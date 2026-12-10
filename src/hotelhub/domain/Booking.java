package hotelhub.domain;

import hotelhub.exception.InvalidStateTransitionException;
import hotelhub.exception.RoomNotAvailableException;
import hotelhub.service.BookingService.StatusChange;
import java.util.Objects;

public final class Booking {

    private final int id;
    private final Guest guest;
    private final Room room;
    private final DateRange dateRange;

    private final boolean extraBed;
    private final boolean airportPickup;
    private final boolean lateCheckout;
    private final String specialRequests;

    private final Money totalPrice;
    private BookingStatus status;

    private Booking(Builder builder) {
        this.id = builder.id;
        this.guest = builder.guest;
        this.room = builder.room;
        this.dateRange = builder.dateRange;

        this.extraBed = builder.extraBed;
        this.airportPickup = builder.airportPickup;
        this.lateCheckout = builder.lateCheckout;
        this.specialRequests = builder.specialRequests;

        this.totalPrice = builder.totalPrice;
        this.status = BookingStatus.PENDING;
    }

    public int getId() {
        return id;
    }

    public Guest getGuest() {
        return guest;
    }

    public Room getRoom() {
        return room;
    }

    public DateRange getDateRange() {
        return dateRange;
    }

    public int getNights() {
        return Math.toIntExact(dateRange.getNights());
    }

    public boolean hasExtraBed() {
        return extraBed;
    }

    public boolean hasAirportPickup() {
        return airportPickup;
    }

    public boolean hasLateCheckout() {
        return lateCheckout;
    }

    public String getSpecialRequests() {
        return specialRequests;
    }

    public Money getTotalPrice() {
        return totalPrice;
    }

    public BookingStatus getStatus() {
        return status;
    }

    /**
     * Integration hook used by BookingService after the State object authorizes
     * an operation. The expected value also protects command restoration from
     * silently overwriting a more recent transition.
     */
    public void transitionTo(StatusChange change) {
        Objects.requireNonNull(change, "Authorized status change is required");
        if (change.booking() != this || status != change.expected()) {
            throw new InvalidStateTransitionException(
                    "Booking " + id + " changed since the operation was prepared");
        }
        status = change.next();
    }

    // Builder Pattern

    public static class Builder {

        private final int id;
        private final Guest guest;
        private final Room room;
        private final DateRange dateRange;

        private boolean extraBed = false;
        private boolean airportPickup = false;
        private boolean lateCheckout = false;
        private String specialRequests = "";

        private Money totalPrice;

        public Builder(int id, Guest guest,
                       Room room, DateRange dateRange) {

            this.id = id;
            this.guest = guest;
            this.room = room;
            this.dateRange = dateRange;
        }

        public Builder extraBed(boolean extraBed) {
            this.extraBed = extraBed;
            return this;
        }

        public Builder airportPickup(boolean airportPickup) {
            this.airportPickup = airportPickup;
            return this;
        }

        public Builder lateCheckout(boolean lateCheckout) {
            this.lateCheckout = lateCheckout;
            return this;
        }

        public Builder specialRequests(String requests) {
            this.specialRequests =
                    requests == null ? "" : requests;
            return this;
        }

        public Builder totalPrice(Money totalPrice) {
            this.totalPrice = totalPrice;
            return this;
        }

        public Booking build() {

            if (id <= 0) {
                throw new IllegalArgumentException(
                        "Invalid booking ID");
            }

            Objects.requireNonNull(guest, "Guest is required");
            Objects.requireNonNull(room, "Room is required");
            Objects.requireNonNull(dateRange, "Dates are required");
            Objects.requireNonNull(totalPrice, "Price is required");

            if (dateRange.getNights() <= 0 ||
                    dateRange.getNights() > Integer.MAX_VALUE) {
                throw new IllegalArgumentException(
                        "Invalid booking duration");
            }

            if (room.getStatus() == RoomStatus.MAINTENANCE) {
                throw new RoomNotAvailableException(
                        "Room is under maintenance");
            }

            if (totalPrice.getAmount().signum() <= 0) {
                throw new IllegalArgumentException(
                        "Invalid booking price");
            }

            return new Booking(this);
        }
    }
}
