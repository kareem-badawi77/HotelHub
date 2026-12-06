package hotelhub.factory;

import hotelhub.domain.Room;
import hotelhub.domain.RoomStatus;
import hotelhub.domain.DoubleRoom;

public class DoubleRoomFactory extends RoomFactory {

    @Override
    public Room createRoom(int number, RoomStatus status) {
        return new DoubleRoom(number, status);
    }
}