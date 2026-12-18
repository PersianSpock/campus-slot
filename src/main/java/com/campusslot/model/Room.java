package com.campusslot.model;

import com.campusslot.exception.InvalidBookingException;
import com.campusslot.exception.ValidationException;
import java.time.Duration;
import java.util.Collection;
import java.util.Collections;
import java.util.Objects;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * A bookable room. Subclasses decide how long a booking may last and how much cleanup
 * time must follow it; everything else is shared here.
 */
public abstract class Room {

    private final Long id;
    private String name;
    private String building;
    private int capacity;
    private boolean active;
    private final SortedSet<String> equipment = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    protected Room(Long id, String name, String building, int capacity, boolean active,
                   Collection<String> equipment) {
        this.id = id;
        this.active = active;
        updateDetails(name, building, capacity);
        replaceEquipment(equipment);
    }

    public abstract RoomType type();

    /** The longest booking this room accepts. */
    public abstract Duration maxBookingDuration();

    /** Time the room stays blocked after each booking. */
    public abstract Duration cleanupDuration();

    /** The interval during which the room is unavailable because of a booking at {@code slot}. */
    public TimeSlot blockedSlot(TimeSlot slot) {
        return slot.extendedBy(cleanupDuration());
    }

    /** Checks the rules this room itself imposes on a booking. */
    public void validateBooking(TimeSlot slot, int attendees) {
        if (attendees < 1) {
            throw new InvalidBookingException("A booking needs at least one attendee.");
        }
        if (attendees > capacity) {
            throw new InvalidBookingException(
                    name + " holds " + capacity + " people; " + attendees + " were requested.");
        }
        if (slot.duration().compareTo(maxBookingDuration()) > 0) {
            throw new InvalidBookingException("A " + type().displayName().toLowerCase()
                    + " can be booked for at most " + maxBookingDuration().toHours() + " hours.");
        }
    }

    public void updateDetails(String name, String building, int capacity) {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Room name is required.");
        }
        if (building == null || building.isBlank()) {
            throw new ValidationException("Building is required.");
        }
        if (capacity < 1) {
            throw new ValidationException("Capacity must be at least 1.");
        }
        this.name = name.trim();
        this.building = building.trim();
        this.capacity = capacity;
    }

    public void replaceEquipment(Collection<String> items) {
        equipment.clear();
        if (items != null) {
            items.stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(item -> !item.isEmpty())
                    .forEach(equipment::add);
        }
    }

    public void archive() {
        active = false;
    }

    public void restore() {
        active = true;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getBuilding() {
        return building;
    }

    public int getCapacity() {
        return capacity;
    }

    public boolean isActive() {
        return active;
    }

    public SortedSet<String> getEquipment() {
        return Collections.unmodifiableSortedSet(equipment);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Room room && id != null && id.equals(room.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return name;
    }
}
