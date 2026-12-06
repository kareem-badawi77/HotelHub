package hotelhub.factory;

import hotelhub.domain.Room;
import hotelhub.domain.RoomStatus;
import hotelhub.domain.SingleRoom;

public class SingleRoomFactory extends RoomFactory {

    @Override
    public Room createRoom(int number, RoomStatus status) {
        return new SingleRoom(number, status);
    }
}