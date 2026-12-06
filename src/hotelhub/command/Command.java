package hotelhub.command;

public interface Command {
    String name();
    void execute();
    void undo();
    void redo();
}
