package com.campusslot.repository.jdbc;

import com.campusslot.database.DatabaseManager;
import com.campusslot.model.Room;
import com.campusslot.model.RoomType;
import com.campusslot.repository.RoomRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public final class JdbcRoomRepository extends JdbcRepository implements RoomRepository {

    private static final String SELECT = "SELECT id, name, type, building, capacity, active FROM rooms";

    public JdbcRoomRepository(DatabaseManager database) {
        super(database);
    }

    @Override
    public Room save(Room room) {
        return inTransaction(() -> {
            long id = insert(
                    "INSERT INTO rooms (name, type, building, capacity, active) VALUES (?, ?, ?, ?, ?)",
                    room.getName(), room.type().name(), room.getBuilding(), room.getCapacity(),
                    room.isActive());
            writeEquipment(id, room);
            return room.type().create(id, room.getName(), room.getBuilding(), room.getCapacity(),
                    room.isActive(), room.getEquipment());
        });
    }

    @Override
    public void update(Room room) {
        inTransaction(() -> {
            execute("UPDATE rooms SET name = ?, building = ?, capacity = ?, active = ? WHERE id = ?",
                    room.getName(), room.getBuilding(), room.getCapacity(), room.isActive(),
                    room.getId());
            execute("DELETE FROM room_equipment WHERE room_id = ?", room.getId());
            writeEquipment(room.getId(), room);
            return null;
        });
    }

    @Override
    public Optional<Room> findById(long id) {
        return queryOne(SELECT + " WHERE id = ?", this::map, id);
    }

    @Override
    public List<Room> findAll() {
        return query(SELECT + " ORDER BY name COLLATE NOCASE", this::map);
    }

    @Override
    public Optional<Room> findByName(String name) {
        return queryOne(SELECT + " WHERE name = ?", this::map, name);
    }

    private void writeEquipment(long roomId, Room room) {
        room.getEquipment().forEach(item ->
                execute("INSERT INTO room_equipment (room_id, equipment) VALUES (?, ?)", roomId, item));
    }

    private Room map(ResultSet row) throws SQLException {
        long id = row.getLong("id");
        List<String> equipment = query(
                "SELECT equipment FROM room_equipment WHERE room_id = ?", r -> r.getString(1), id);
        return RoomType.valueOf(row.getString("type")).create(id, row.getString("name"),
                row.getString("building"), row.getInt("capacity"), row.getInt("active") == 1,
                equipment);
    }
}
