package com.campusslot.exception;

import com.campusslot.model.Booking;
import java.util.List;

/** Thrown when a booking request clashes with existing bookings of the room or the student. */
public class BookingConflictException extends CampusSlotException {

    /** Says whose schedule the request clashes with. */
    public enum ConflictType { ROOM, STUDENT }

    private final ConflictType type;
    private final List<Booking> conflicts;

    public BookingConflictException(ConflictType type, String message, List<Booking> conflicts) {
        super(message);
        this.type = type;
        this.conflicts = List.copyOf(conflicts);
    }

    public ConflictType getType() {
        return type;
    }

    /** The existing bookings the request clashes with, never empty. */
    public List<Booking> getConflicts() {
        return conflicts;
    }
}
