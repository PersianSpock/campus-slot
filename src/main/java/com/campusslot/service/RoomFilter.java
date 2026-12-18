package com.campusslot.service;

import com.campusslot.model.Room;
import com.campusslot.model.RoomType;
import java.util.Locale;

/**
 * Search criteria for rooms. A null or blank criterion matches every room.
 *
 * @param text            matched against name, building and equipment, ignoring case
 * @param includeArchived whether archived rooms are returned
 */
public record RoomFilter(String text, RoomType type, String building, Integer minCapacity,
                         boolean includeArchived) {

    public static RoomFilter activeOnly() {
        return new RoomFilter(null, null, null, null, false);
    }

    public boolean matches(Room room) {
        return (includeArchived || room.isActive())
                && (type == null || room.type() == type)
                && (building == null || building.isBlank() || room.getBuilding().equalsIgnoreCase(building))
                && (minCapacity == null || room.getCapacity() >= minCapacity)
                && matchesText(room);
    }

    private boolean matchesText(Room room) {
        if (text == null || text.isBlank()) {
            return true;
        }
        String needle = text.trim().toLowerCase(Locale.ROOT);
        return room.getName().toLowerCase(Locale.ROOT).contains(needle)
                || room.getBuilding().toLowerCase(Locale.ROOT).contains(needle)
                || room.getEquipment().stream()
                        .anyMatch(item -> item.toLowerCase(Locale.ROOT).contains(needle));
    }
}
