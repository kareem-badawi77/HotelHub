package hotelhub.notification;

import java.time.Instant;

public record AuditEntry(Instant occurredAt, String action, String details) { }
