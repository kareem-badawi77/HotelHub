package hotelhub.service;

import hotelhub.command.CommandHistory;
import hotelhub.housekeeping.HousekeepingService;
import hotelhub.notification.AuditLog;
import hotelhub.repository.RoomRepository;

/** Wiring result created by Main; no service locates its own dependencies. */
public record OperationsContext(BookingService bookings, HousekeepingService housekeeping,
                                CommandHistory history, RoomRepository rooms, AuditLog audit) { }
