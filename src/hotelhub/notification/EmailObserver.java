package hotelhub.notification;

import java.util.Objects;

public final class EmailObserver implements BookingObserver {
    private final MessageSender sender;
    public EmailObserver(MessageSender sender) { this.sender = Objects.requireNonNull(sender); }

    @Override public void onBookingEvent(BookingEvent event) {
        sender.send(event.guest().getEmail().getValue(), event.description());
    }
}
