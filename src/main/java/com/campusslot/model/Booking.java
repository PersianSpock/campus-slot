package com.campusslot.model;

import com.campusslot.exception.InvalidBookingException;
import java.time.LocalDateTime;
import java.util.Objects;

/** A reservation of one room by one student for one time slot. */
public final class Booking {

    private final Long id;
    private final Student student;
    private final Room room;
    private TimeSlot slot;
    private final int attendees;
    private BookingStatus status;
    private final LocalDateTime createdAt;

    private Booking(Long id, Student student, Room room, TimeSlot slot, int attendees,
                    BookingStatus status, LocalDateTime createdAt) {
        this.id = id;
        this.student = Objects.requireNonNull(student, "student");
        this.room = Objects.requireNonNull(room, "room");
        this.slot = Objects.requireNonNull(slot, "slot");
        this.attendees = attendees;
        this.status = Objects.requireNonNull(status, "status");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    /** Creates a new confirmed booking after checking the room's own rules. */
    public static Booking create(Student student, Room room, TimeSlot slot, int attendees,
                                 LocalDateTime createdAt) {
        room.validateBooking(slot, attendees);
        return new Booking(null, student, room, slot, attendees, BookingStatus.CONFIRMED, createdAt);
    }

    /**
     * Rebuilds a stored booking. Room rules are not rechecked, because a room may have
     * been edited since the booking was made and history must still load.
     */
    public static Booking restore(Long id, Student student, Room room, TimeSlot slot, int attendees,
                                  BookingStatus status, LocalDateTime createdAt) {
        return new Booking(id, student, room, slot, attendees, status, createdAt);
    }

    public Booking withId(long newId) {
        return new Booking(newId, student, room, slot, attendees, status, createdAt);
    }

    public void cancel() {
        if (status == BookingStatus.CANCELLED) {
            throw new InvalidBookingException("This booking is already cancelled.");
        }
        status = BookingStatus.CANCELLED;
    }

    public void reschedule(TimeSlot newSlot) {
        if (status == BookingStatus.CANCELLED) {
            throw new InvalidBookingException("A cancelled booking cannot be rescheduled.");
        }
        room.validateBooking(newSlot, attendees);
        slot = newSlot;
    }

    public boolean isConfirmed() {
        return status == BookingStatus.CONFIRMED;
    }

    /** True while the booking is confirmed and has not ended. */
    public boolean isUpcoming(LocalDateTime now) {
        return isConfirmed() && slot.end().isAfter(now);
    }

    /** The interval during which this booking keeps its room unavailable, cleanup included. */
    public TimeSlot blockedSlot() {
        return room.blockedSlot(slot);
    }

    /** True if a booking of the same room at {@code candidate} would clash with this one. */
    public boolean blocksRoomFor(TimeSlot candidate) {
        return isConfirmed() && blockedSlot().overlaps(room.blockedSlot(candidate));
    }

    /** True if the student would be double booked by a booking at {@code candidate}. */
    public boolean occupiesStudentDuring(TimeSlot candidate) {
        return isConfirmed() && slot.overlaps(candidate);
    }

    public Long getId() {
        return id;
    }

    public Student getStudent() {
        return student;
    }

    public Room getRoom() {
        return room;
    }

    public TimeSlot getSlot() {
        return slot;
    }

    public int getAttendees() {
        return attendees;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Booking booking && id != null && id.equals(booking.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
