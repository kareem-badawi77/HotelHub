package hotelhub.notification;

@FunctionalInterface
public interface BookingObserver {
    void onBookingEvent(BookingEvent event);
}
