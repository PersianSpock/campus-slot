package com.campusslot.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.campusslot.exception.InvalidBookingException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class BookingTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 15);
    private static final LocalDateTime NOW = DAY.atTime(9, 0);

    private final Student student = new Student(1L, "S1001", "Ada Park", "ada@campus.edu", true);
    private final Room study = RoomType.STUDY_ROOM.create(1L, "Study 1", "Main", 4, true, List.of());
    private final Room lab = RoomType.COMPUTER_LAB.create(2L, "Lab A", "Main", 20, true, List.of());

    private static TimeSlot slot(String start, String end) {
        return TimeSlot.of(DAY, LocalTime.parse(start), LocalTime.parse(end));
    }

    @Test
    void aNewBookingIsConfirmed() {
        Booking booking = Booking.create(student, study, slot("10:00", "11:00"), 2, NOW);
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        assertTrue(booking.isUpcoming(NOW));
    }

    @Test
    void creationAppliesTheRoomRules() {
        assertThrows(InvalidBookingException.class,
                () -> Booking.create(student, study, slot("10:00", "13:00"), 2, NOW));
    }

    @Test
    void aStudyRoomIsFreeImmediatelyAfterABooking() {
        Booking booking = Booking.create(student, study, slot("10:00", "11:00"), 2, NOW);
        assertFalse(booking.blocksRoomFor(slot("11:00", "12:00")));
        assertFalse(booking.blocksRoomFor(slot("09:00", "10:00")));
        assertTrue(booking.blocksRoomFor(slot("10:30", "11:30")));
    }

    @Test
    void aLabStaysBlockedDuringCleanupOnBothSides() {
        Booking booking = Booking.create(student, lab, slot("10:00", "12:00"), 10, NOW);
        assertTrue(booking.blocksRoomFor(slot("12:00", "13:00")), "starts during cleanup");
        assertFalse(booking.blocksRoomFor(slot("12:15", "13:00")), "starts after cleanup");
        assertTrue(booking.blocksRoomFor(slot("09:00", "10:00")), "its own cleanup would overrun");
        assertFalse(booking.blocksRoomFor(slot("09:00", "09:45")), "cleanup ends in time");
    }

    @Test
    void cleanupDoesNotOccupyTheStudent() {
        Booking booking = Booking.create(student, lab, slot("10:00", "12:00"), 10, NOW);
        assertFalse(booking.occupiesStudentDuring(slot("12:00", "13:00")));
        assertTrue(booking.occupiesStudentDuring(slot("11:45", "13:00")));
    }

    @Test
    void aCancelledBookingBlocksNothingAndCannotBeCancelledAgain() {
        Booking booking = Booking.create(student, lab, slot("10:00", "12:00"), 10, NOW);
        booking.cancel();
        assertFalse(booking.blocksRoomFor(slot("10:00", "12:00")));
        assertFalse(booking.isUpcoming(NOW));
        assertThrows(InvalidBookingException.class, booking::cancel);
    }

    @Test
    void aBookingStopsBeingUpcomingWhenItEnds() {
        Booking booking = Booking.create(student, study, slot("10:00", "11:00"), 2, NOW);
        assertTrue(booking.isUpcoming(DAY.atTime(10, 30)), "in progress still counts");
        assertFalse(booking.isUpcoming(DAY.atTime(11, 0)));
    }

    @Test
    void aFailedRescheduleKeepsTheOriginalSlot() {
        Booking booking = Booking.create(student, study, slot("10:00", "11:00"), 2, NOW);
        assertThrows(InvalidBookingException.class, () -> booking.reschedule(slot("10:00", "13:00")));
        assertEquals(slot("10:00", "11:00"), booking.getSlot());
    }
}
