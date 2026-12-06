package hotelhub.factory;

import hotelhub.domain.Room;
import hotelhub.domain.RoomStatus;
import hotelhub.domain.SuiteRoom;

public class SuiteRoomFactory extends RoomFactory {

    @Override
    public Room createRoom(int number, RoomStatus status) {
        return new SuiteRoom(number, status);
    }
}