package hotelhub.notification;

/** Inject a console sender for the demo, or a real transport in a later integration. */
@FunctionalInterface
public interface MessageSender {
    void send(String recipient, String message);
}
