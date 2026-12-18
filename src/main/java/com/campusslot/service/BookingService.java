package com.campusslot.service;

import com.campusslot.exception.EntityNotFoundException;
import com.campusslot.exception.InvalidBookingException;
import com.campusslot.model.Booking;
import com.campusslot.model.Room;
import com.campusslot.model.Student;
import com.campusslot.model.TimeSlot;
import com.campusslot.repository.BookingRepository;
import com.campusslot.repository.RoomRepository;
import com.campusslot.repository.StudentRepository;
import com.campusslot.repository.TransactionRunner;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * The booking engine: creates, reschedules and cancels bookings. Each operation checks
 * the rules and writes inside one transaction, so a failed operation changes nothing.
 */
public class BookingService {

    private final BookingRepository bookings;
    private final StudentRepository students;
    private final RoomRepository rooms;
    private final BookingValidator validator;
    private final TransactionRunner transactions;
    private final Clock clock;

    public BookingService(BookingRepository bookings, StudentRepository students, RoomRepository rooms,
                          BookingValidator validator, TransactionRunner transactions, Clock clock) {
        this.bookings = bookings;
        this.students = students;
        this.rooms = rooms;
        this.validator = validator;
        this.transactions = transactions;
        this.clock = clock;
    }

    public Booking create(long studentId, long roomId, TimeSlot slot, int attendees) {
        return transactions.inTransaction(() -> {
            Student student = students.findById(studentId)
                    .orElseThrow(() -> new EntityNotFoundException("Student", studentId));
            Room room = rooms.findById(roomId)
                    .orElseThrow(() -> new EntityNotFoundException("Room", roomId));
            validator.validate(student, room, slot, attendees, null);
            return bookings.save(Booking.create(student, room, slot, attendees, now()));
        });
    }

    /** Moves an upcoming booking to {@code newSlot}. The booking is unchanged if this fails. */
    public Booking reschedule(long bookingId, TimeSlot newSlot) {
        return transactions.inTransaction(() -> {
            Booking booking = requireUpcoming(bookingId, "rescheduled");
            validator.validate(booking.getStudent(), booking.getRoom(), newSlot,
                    booking.getAttendees(), bookingId);
            booking.reschedule(newSlot);
            bookings.update(booking);
            return booking;
        });
    }

    /** Cancels an upcoming booking and releases its slot. */
    public Booking cancel(long bookingId) {
        return transactions.inTransaction(() -> {
            Booking booking = requireUpcoming(bookingId, "cancelled");
            booking.cancel();
            bookings.update(booking);
            return booking;
        });
    }

    public Booking get(long bookingId) {
        return bookings.findById(bookingId)
                .orElseThrow(() -> new EntityNotFoundException("Booking", bookingId));
    }

    /** Every booking, newest first. */
    public List<Booking> findAll() {
        return bookings.findAll();
    }

    /** Bookings of any status that start on {@code date}, in start order. */
    public List<Booking> findOn(LocalDate date) {
        return bookings.findStartingBetween(date.atStartOfDay(), date.plusDays(1).atStartOfDay());
    }

    /** Confirmed bookings that have not ended, soonest first. */
    public List<Booking> findUpcoming() {
        return bookings.findUpcoming(now());
    }

    /** Confirmed bookings of one room on one day, in start order. */
    public List<Booking> roomSchedule(long roomId, LocalDate date) {
        return bookings.findConfirmedByRoomOn(roomId, date).stream()
                .sorted(Comparator.comparing(Booking::getSlot))
                .toList();
    }

    private Booking requireUpcoming(long bookingId, String action) {
        Booking booking = get(bookingId);
        if (!booking.isUpcoming(now())) {
            throw new InvalidBookingException(
                    "Only an upcoming booking can be " + action + ".");
        }
        return booking;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
