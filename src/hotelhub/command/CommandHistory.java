package hotelhub.command;

import hotelhub.exception.CommandException;
import hotelhub.notification.AuditLog;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/** Move a command between stacks only after it succeeds. */
public final class CommandHistory {
    private final Deque<Command> undo = new ArrayDeque<>();
    private final Deque<Command> redo = new ArrayDeque<>();
    private final AuditLog audit;

    public CommandHistory(AuditLog audit) { this.audit = Objects.requireNonNull(audit); }

    public void execute(Command command) {
        Objects.requireNonNull(command);
        run("COMMAND_EXECUTE", command, command::execute);
        undo.push(command);
        redo.clear();
    }

    public void undo() {
        if (undo.isEmpty()) {
            audit.record("COMMAND_UNDO_FAILED", "Nothing to undo");
            throw new CommandException("Nothing to undo");
        }
        Command command = undo.peek();
        run("COMMAND_UNDO", command, command::undo);
        undo.pop();
        redo.push(command);
    }

    public void redo() {
        if (redo.isEmpty()) {
            audit.record("COMMAND_REDO_FAILED", "Nothing to redo");
            throw new CommandException("Nothing to redo");
        }
        Command command = redo.peek();
        run("COMMAND_REDO", command, command::redo);
        redo.pop();
        undo.push(command);
    }

    public int undoCount() { return undo.size(); }
    public int redoCount() { return redo.size(); }

    private void run(String operation, Command command, Runnable action) {
        try {
            action.run();
            audit.record(operation, command.name());
        } catch (RuntimeException failure) {
            audit.record(operation + "_FAILED", command.name() + ": " + failure.getMessage());
            throw failure;
        }
    }
}
