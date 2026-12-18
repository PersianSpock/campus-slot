package com.campusslot.repository;

import com.campusslot.model.Booking;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface BookingRepository extends CrudRepository<Booking> {

    /** Every booking of the student, newest first. */
    List<Booking> findByStudent(long studentId);

    /** Confirmed bookings of the room that start on {@code date}, in start order. */
    List<Booking> findConfirmedByRoomOn(long roomId, LocalDate date);

    /** Confirmed bookings of the student that start on {@code date}, in start order. */
    List<Booking> findConfirmedByStudentOn(long studentId, LocalDate date);

    /** Confirmed bookings of the student that end after {@code now}. */
    List<Booking> findUpcomingByStudent(long studentId, LocalDateTime now);

    /** Confirmed bookings of the room that end after {@code now}. */
    List<Booking> findUpcomingByRoom(long roomId, LocalDateTime now);

    /** Confirmed bookings that end after {@code now}, in start order. */
    List<Booking> findUpcoming(LocalDateTime now);

    /** Bookings of any status that start in {@code [from, to)}, in start order. */
    List<Booking> findStartingBetween(LocalDateTime from, LocalDateTime to);
}
