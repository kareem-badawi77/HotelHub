package hotelhub.command;

import hotelhub.domain.Booking;
import hotelhub.exception.CommandException;
import hotelhub.service.BookingService;
import hotelhub.service.BookingSnapshot;
import java.util.Objects;

/** Shared command mechanics; concrete commands only supply their own action. */
public abstract class BookingCommand implements Command {
    private final BookingService service;
    private BookingSnapshot before;
    private BookingSnapshot after;
    private boolean applied;

    protected BookingCommand(BookingService service) {
        this.service = Objects.requireNonNull(service);
    }

    protected final BookingService service() { return service; }
    protected abstract Booking target();
    protected abstract void perform();

    @Override public final void execute() {
        if (before != null) {
            throw new CommandException("This command has already executed; use undo/redo");
        }
        Booking booking = target();
        BookingSnapshot candidateBefore = service.snapshot(booking);
        perform();
        before = candidateBefore;
        after = service.snapshot(booking);
        applied = true;
    }

    @Override public final void undo() {
        if (!applied) {
            throw new CommandException("Command has not executed or is already undone");
        }
        service.restore(before, after, "UNDO " + name());
        applied = false;
    }

    @Override public final void redo() {
        if (before == null || applied) {
            throw new CommandException("Command must be undone before redo");
        }
        service.restore(after, before, "REDO " + name());
        applied = true;
    }
}
