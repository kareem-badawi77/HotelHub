package hotelhub.factory;

import hotelhub.domain.Room;
import hotelhub.domain.RoomStatus;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class RoomLoader {

    private final Map<String, RoomFactory> factories;

    public RoomLoader(Map<String, RoomFactory> factories) {
        this.factories = Map.copyOf(factories);
    }

    public List<Room> loadRooms(String filePath)
            throws IOException {

        List<Room> rooms = new ArrayList<>();
        Set<Integer> roomNumbers = new HashSet<>();

        List<String> lines =
                Files.readAllLines(Path.of(filePath));

        for (String line : lines) {

            line = line.trim();

            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }

            String[] parts = line.split(";", -1);

            if (parts.length < 2 || parts.length > 3) {
                throw new IllegalArgumentException(
                        "Invalid room data: " + line);
            }

            String type = parts[0].trim();
            int number = Integer.parseInt(parts[1].trim());

            RoomStatus status = RoomStatus.AVAILABLE;

            if (parts.length == 3) {
                status = RoomStatus.valueOf(parts[2].trim());
            }

            RoomFactory factory = factories.get(type);

            if (factory == null) {
                throw new IllegalArgumentException(
                        "Unknown room type: " + type);
            }

            if (!roomNumbers.add(number)) {
                throw new IllegalArgumentException(
                        "Duplicate room number: " + number);
            }

            Room room = factory.createRoom(number, status);

            rooms.add(room);
        }

        return List.copyOf(rooms);
    }
}