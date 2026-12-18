package com.campusslot.service;

import com.campusslot.exception.BookingConflictException;
import com.campusslot.exception.BookingConflictException.ConflictType;
import com.campusslot.exception.CampusSlotException;
import com.campusslot.exception.InvalidBookingException;
import com.campusslot.model.Booking;
import com.campusslot.model.BookingPolicy;
import com.campusslot.model.Room;
import com.campusslot.model.Student;
import com.campusslot.model.TimeSlot;
import com.campusslot.repository.BookingRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Predicate;

/**
 * Checks a booking request against every rule. Shared by the booking engine, which
 * enforces the rules, and the scheduling engine, which searches for slots that pass them.
 */
public class BookingValidator {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final BookingRepository bookings;
    private final Clock clock;

    public BookingValidator(BookingRepository bookings, Clock clock) {
        this.bookings = bookings;
        this.clock = clock;
    }

    /**
     * Validates a request.
     *
     * @param ignoredBookingId the booking being rescheduled, which must not clash with
     *                         itself or count toward the quota; null for a new booking
     * @throws InvalidBookingException  if a rule other than a clash is broken
     * @throws BookingConflictException if the student or the room is already booked
     */
    public void validate(Student student, Room room, TimeSlot slot, int attendees,
                         Long ignoredBookingId) {
        LocalDateTime now = LocalDateTime.now(clock);
        Predicate<Booking> isOther = booking -> !booking.getId().equals(ignoredBookingId);

        if (!student.isActive()) {
            throw new InvalidBookingException(student.getName() + "'s account is inactive.");
        }
        if (!room.isActive()) {
            throw new InvalidBookingException(room.getName() + " is archived and cannot be booked.");
        }
        BookingPolicy.validate(slot, now);
        room.validateBooking(slot, attendees);

        long upcoming = bookings.findUpcomingByStudent(student.getId(), now).stream()
                .filter(isOther)
                .count();
        if (upcoming >= BookingPolicy.MAX_UPCOMING_PER_STUDENT) {
            throw new InvalidBookingException(student.getName() + " already has "
                    + BookingPolicy.MAX_UPCOMING_PER_STUDENT + " upcoming bookings, the maximum allowed.");
        }

        List<Booking> studentClashes = bookings.findConfirmedByStudentOn(student.getId(), slot.date())
                .stream()
                .filter(isOther)
                .filter(booking -> booking.occupiesStudentDuring(slot))
                .toList();
        if (!studentClashes.isEmpty()) {
            Booking clash = studentClashes.get(0);
            throw new BookingConflictException(ConflictType.STUDENT, student.getName()
                    + " already has a booking in " + clash.getRoom().getName() + " "
                    + describe(clash.getSlot()) + ".", studentClashes);
        }

        List<Booking> roomClashes = bookings.findConfirmedByRoomOn(room.getId(), slot.date())
                .stream()
                .filter(isOther)
                .filter(booking -> booking.blocksRoomFor(slot))
                .toList();
        if (!roomClashes.isEmpty()) {
            Booking clash = roomClashes.get(0);
            String cleanup = room.cleanupDuration().isZero() ? ""
                    : " (plus " + room.cleanupDuration().toMinutes() + " min cleanup)";
            throw new BookingConflictException(ConflictType.ROOM, room.getName()
                    + " is reserved " + describe(clash.getSlot()) + cleanup + ".", roomClashes);
        }
    }

    /** True if the request passes every rule. */
    public boolean isBookable(Student student, Room room, TimeSlot slot, int attendees,
                              Long ignoredBookingId) {
        try {
            validate(student, room, slot, attendees, ignoredBookingId);
            return true;
        } catch (CampusSlotException e) {
            return false;
        }
    }

    private static String describe(TimeSlot slot) {
        return slot.start().format(TIME) + "-" + slot.end().format(TIME);
    }
}
