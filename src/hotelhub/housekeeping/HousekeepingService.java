package hotelhub.housekeeping;

import hotelhub.domain.Room;
import hotelhub.domain.RoomStatus;
import hotelhub.exception.HousekeepingException;
import hotelhub.notification.AuditLog;
import hotelhub.repository.RoomRepository;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class HousekeepingService {
    private final RoomRepository rooms;
    private final Clock clock;
    private final AuditLog audit;
    private final Map<Integer, HousekeepingTask> tasks = new LinkedHashMap<>();

    public HousekeepingService(RoomRepository rooms, Clock clock, AuditLog audit) {
        this.rooms = Objects.requireNonNull(rooms);
        this.clock = Objects.requireNonNull(clock);
        this.audit = Objects.requireNonNull(audit);
    }

    public List<HousekeepingTask> tasks() { return List.copyOf(tasks.values()); }

    public List<HousekeepingTask> pendingTasks() {
        return tasks.values().stream().filter(task -> !task.completed()).toList();
    }

    public Optional<HousekeepingTask> taskFor(int bookingId) {
        return Optional.ofNullable(tasks.get(bookingId));
    }

    /** Called during checkout prevalidation, before any booking/room mutation. */
    public void requireNoTask(int bookingId) {
        if (tasks.containsKey(bookingId)) {
            throw new HousekeepingException("A cleaning task already exists for booking " + bookingId);
        }
    }

    public void schedule(int bookingId, int roomNumber) {
        requireNoTask(bookingId);
        tasks.put(bookingId, new HousekeepingTask(bookingId, roomNumber, clock.instant(), false));
        audit.record("HOUSEKEEPING_SCHEDULED", "booking=" + bookingId + " room=" + roomNumber);
    }

    public void markCleaned(int bookingId) {
        try {
            HousekeepingTask task = taskFor(bookingId).orElseThrow(() ->
                    new HousekeepingException("Cleaning task not found: " + bookingId));
            if (task.completed()) {
                throw new HousekeepingException("Cleaning task is already completed: " + bookingId);
            }
            Room room = rooms.findByNumber(task.roomNumber()).orElseThrow(() ->
                    new HousekeepingException("Room not found: " + task.roomNumber()));
            if (room.getStatus() != RoomStatus.DIRTY) {
                throw new HousekeepingException("Only a DIRTY room can complete this task; room is "
                        + room.getStatus());
            }
            room.setStatus(RoomStatus.AVAILABLE);
            tasks.put(bookingId, task.complete());
            audit.record("HOUSEKEEPING_COMPLETED", "booking=" + bookingId + " room=" + room.getNumber());
        } catch (RuntimeException failure) {
            audit.record("HOUSEKEEPING_FAILED", "booking=" + bookingId + ": " + failure.getMessage());
            throw failure;
        }
    }

    /** Internal integration hook, invoked only after BookingService validates a snapshot. */
    public void restoreTask(int bookingId, Optional<HousekeepingTask> task) {
        tasks.remove(bookingId);
        task.ifPresent(value -> tasks.put(bookingId, value));
    }
}
