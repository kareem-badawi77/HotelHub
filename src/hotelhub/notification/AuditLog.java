package hotelhub.notification;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class AuditLog implements BookingObserver {
    private final Clock clock;
    private final List<AuditEntry> entries = new ArrayList<>();

    public AuditLog(Clock clock) { this.clock = Objects.requireNonNull(clock); }

    public void record(String action, String details) {
        entries.add(new AuditEntry(clock.instant(), action, details));
    }

    @Override public void onBookingEvent(BookingEvent event) {
        entries.add(new AuditEntry(event.occurredAt(), event.operation(), event.description()));
    }

    public List<AuditEntry> entries() { return List.copyOf(entries); }
}
