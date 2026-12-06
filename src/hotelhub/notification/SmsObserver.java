package hotelhub.notification;

import java.util.Objects;

public final class SmsObserver implements BookingObserver {
    private final MessageSender sender;
    public SmsObserver(MessageSender sender) { this.sender = Objects.requireNonNull(sender); }

    @Override public void onBookingEvent(BookingEvent event) {
        if (event.guest().hasPhone()) {
            sender.send(event.guest().getPhone(), event.description());
        }
    }
}
