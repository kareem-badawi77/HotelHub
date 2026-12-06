package hotelhub.factory;

import hotelhub.domain.Room;
import hotelhub.domain.RoomStatus;

public abstract class RoomFactory {

    public abstract Room createRoom(
            int number, RoomStatus status);
}