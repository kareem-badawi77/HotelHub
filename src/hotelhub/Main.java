package hotelhub;

import hotelhub.domain.*;
import java.time.LocalDate;
import hotelhub.repository.*;

public class Main {

    public static void main(String[] args) {

        Guest guest = new Guest(
                "Ahmad",
                new Email("ahmad@mail.com"),
                null,
                MembershipLevel.REGULAR
        );

        Room room = new SingleRoom(
                101,
                RoomStatus.AVAILABLE
        );

        DateRange dates = new DateRange(
                LocalDate.of(2027, 1, 10),
                LocalDate.of(2027, 1, 13)
        );

        Booking booking = new Booking.Builder(
                1, guest, room, dates
        )
                .extraBed(true)
                .airportPickup(true)
                .specialRequests("Quiet room")
                .totalPrice(Money.of("249.40"))
                .build();

        System.out.println("Booking ID: " + booking.getId());
        System.out.println("Guest: " + booking.getGuest().getName());
        System.out.println("Room: " + booking.getRoom().getNumber());
        System.out.println("Nights: " + booking.getNights());
        System.out.println("Extra bed: " + booking.hasExtraBed());
        System.out.println("Airport pickup: " + booking.hasAirportPickup());
        System.out.println("Late checkout: " + booking.hasLateCheckout());
        System.out.println("Total: " + booking.getTotalPrice());
        System.out.println("Status: " + booking.getStatus());

        System.out.println("\n--- Repository Test ---");

        BookingRepository bookingRepo =
                new InMemoryBookingRepository();

        bookingRepo.save(booking);

        System.out.println("Saved bookings: " +
                bookingRepo.findAll().size());

        System.out.println("Booking exists: " +
                bookingRepo.findById(booking.getId()).isPresent());

        RoomRepository roomRepo =
                new InMemoryRoomRepository();

        roomRepo.save(booking.getRoom());

        System.out.println("Saved rooms: " +
                roomRepo.findAll().size());

        System.out.println("Room exists: " +
                roomRepo.findByNumber(
                        booking.getRoom().getNumber()
                ).isPresent());

        System.out.println("Room 999 exists: " +
                roomRepo.findByNumber(999).isPresent());
    }
}