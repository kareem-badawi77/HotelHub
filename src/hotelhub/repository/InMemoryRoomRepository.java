package hotelhub.repository;

import hotelhub.domain.Room;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryRoomRepository
        implements RoomRepository {

    private final Map<Integer, Room> rooms =
            new LinkedHashMap<>();

    @Override
    public void save(Room room) {
        rooms.put(room.getNumber(), room);
    }

    @Override
    public Optional<Room> findByNumber(int number) {
        return Optional.ofNullable(rooms.get(number));
    }

    @Override
    public List<Room> findAll() {
        return List.copyOf(rooms.values());
    }
}