package hotelhub.domain;

import java.math.BigDecimal;
import java.util.Objects;

public abstract class Room {

    private final int number;
    private RoomStatus status;

    protected Room(int number, RoomStatus status) {
        if (number <= 0) {
            throw new IllegalArgumentException(
                    "Invalid room number");
        }

        this.number = number;
        this.status = Objects.requireNonNull(status);
    }

    public int getNumber() {
        return number;
    }

    public RoomStatus getStatus() {
        return status;
    }

    public void setStatus(RoomStatus status) {
        this.status = Objects.requireNonNull(status);
    }

    public abstract String getType();

    public abstract BigDecimal calculatePrice(int nights);
}