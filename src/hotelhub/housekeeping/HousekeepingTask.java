package hotelhub.housekeeping;

import java.time.Instant;
import java.util.Objects;

/** Task ID equals booking ID. Immutable values make undo snapshots safe. */
public record HousekeepingTask(int bookingId, int roomNumber,
                               Instant createdAt, boolean completed) {
    public HousekeepingTask { Objects.requireNonNull(createdAt); }

    public HousekeepingTask complete() {
        return new HousekeepingTask(bookingId, roomNumber, createdAt, true);
    }
}
