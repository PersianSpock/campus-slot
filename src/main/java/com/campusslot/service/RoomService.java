package com.campusslot.service;

import com.campusslot.exception.DuplicateEntityException;
import com.campusslot.exception.EntityNotFoundException;
import com.campusslot.exception.ValidationException;
import com.campusslot.model.Room;
import com.campusslot.model.RoomType;
import com.campusslot.repository.BookingRepository;
import com.campusslot.repository.RoomRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/** Creates, edits, archives and searches rooms. */
public class RoomService {

    private final RoomRepository rooms;
    private final BookingRepository bookings;
    private final Clock clock;

    public RoomService(RoomRepository rooms, BookingRepository bookings, Clock clock) {
        this.rooms = rooms;
        this.bookings = bookings;
        this.clock = clock;
    }

    public Room create(RoomType type, String name, String building, int capacity,
                       Collection<String> equipment) {
        Room room = type.create(null, name, building, capacity, true, equipment);
        requireUniqueName(room.getName(), null);
        return rooms.save(room);
    }

    public Room update(long id, String name, String building, int capacity,
                       Collection<String> equipment) {
        Room room = get(id);
        room.updateDetails(name, building, capacity);
        room.replaceEquipment(equipment);
        requireUniqueName(room.getName(), id);
        rooms.update(room);
        return room;
    }

    /** Archives a room. Refused while the room still has upcoming bookings. */
    public void archive(long id) {
        Room room = get(id);
        int upcoming = bookings.findUpcomingByRoom(id, LocalDateTime.now(clock)).size();
        if (upcoming > 0) {
            throw new ValidationException(room.getName() + " has " + upcoming
                    + " upcoming booking(s). Cancel them before archiving the room.");
        }
        room.archive();
        rooms.update(room);
    }

    public void restore(long id) {
        Room room = get(id);
        room.restore();
        rooms.update(room);
    }

    public Room get(long id) {
        return rooms.findById(id).orElseThrow(() -> new EntityNotFoundException("Room", id));
    }

    public List<Room> search(RoomFilter filter) {
        return rooms.findAll().stream().filter(filter::matches).toList();
    }

    public List<Room> findActive() {
        return search(RoomFilter.activeOnly());
    }

    /** The distinct building names in alphabetical order. */
    public List<String> buildings() {
        return rooms.findAll().stream()
                .map(Room::getBuilding)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    private void requireUniqueName(String name, Long ownId) {
        rooms.findByName(name)
                .filter(existing -> !existing.getId().equals(ownId))
                .ifPresent(existing -> {
                    throw new DuplicateEntityException("A room named " + name + " already exists.");
                });
    }
}
