package com.campusslot.service;

import static com.campusslot.TestSupport.NOW;
import static com.campusslot.TestSupport.TODAY;
import static com.campusslot.TestSupport.slot;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.campusslot.AppContext;
import com.campusslot.TestSupport;
import com.campusslot.TestSupport.MutableClock;
import com.campusslot.exception.BookingConflictException;
import com.campusslot.exception.BookingConflictException.ConflictType;
import com.campusslot.exception.InvalidBookingException;
import com.campusslot.model.Booking;
import com.campusslot.model.BookingStatus;
import com.campusslot.model.Room;
import com.campusslot.model.RoomType;
import com.campusslot.model.Student;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BookingServiceTest {

    private MutableClock clock;
    private AppContext app;
    private BookingService bookings;
    private Student ada;
    private Student ben;
    private Room study;
    private Room lab;
    private Room forum;

    @BeforeEach
    void setUp() {
        clock = TestSupport.clock();
        app = TestSupport.inMemoryApp(clock);
        bookings = app.bookingService();
        ada = app.studentService().register("S1001", "Ada Park", "ada@campus.edu");
        ben = app.studentService().register("S1002", "Ben Osei", "ben@campus.edu");
        study = app.roomService().create(RoomType.STUDY_ROOM, "Study 1", "Library", 4, List.of());
        lab = app.roomService().create(RoomType.COMPUTER_LAB, "Lab A", "Turing", 20, List.of());
        forum = app.roomService().create(RoomType.CONFERENCE_ROOM, "Forum", "Turing", 40, List.of());
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    @Test
    void aValidBookingIsAcceptedAndStored() {
        Booking booking = bookings.create(ada.getId(), study.getId(), slot("10:00", "11:30"), 3);
        Booking stored = bookings.get(booking.getId());
        assertEquals(BookingStatus.CONFIRMED, stored.getStatus());
        assertEquals(slot("10:00", "11:30"), stored.getSlot());
        assertEquals(NOW, stored.getCreatedAt());
    }

    @Test
    void anOverlappingRoomBookingIsRejected() {
        Booking first = bookings.create(ada.getId(), study.getId(), slot("10:00", "12:00"), 2);
        BookingConflictException conflict = assertThrows(BookingConflictException.class,
                () -> bookings.create(ben.getId(), study.getId(), slot("11:00", "12:30"), 2));
        assertEquals(ConflictType.ROOM, conflict.getType());
        assertEquals(List.of(first), conflict.getConflicts());
    }

    @Test
    void adjacentStudyRoomBookingsAreAccepted() {
        bookings.create(ada.getId(), study.getId(), slot("10:00", "11:00"), 2);
        assertDoesNotThrow(() -> bookings.create(ben.getId(), study.getId(), slot("11:00", "12:00"), 2));
        assertDoesNotThrow(() -> bookings.create(ben.getId(), study.getId(), slot("09:00", "10:00"), 2));
    }

    @Test
    void aBookingDuringLabCleanupIsRejected() {
        bookings.create(ada.getId(), lab.getId(), slot("10:00", "12:00"), 10);
        assertThrows(BookingConflictException.class,
                () -> bookings.create(ben.getId(), lab.getId(), slot("12:00", "13:00"), 10));
        assertDoesNotThrow(() -> bookings.create(ben.getId(), lab.getId(), slot("12:15", "13:00"), 10));
    }

    @Test
    void aBookingWhoseOwnCleanupWouldOverrunTheNextOneIsRejected() {
        bookings.create(ada.getId(), forum.getId(), slot("14:00", "15:00"), 10);
        assertThrows(BookingConflictException.class,
                () -> bookings.create(ben.getId(), forum.getId(), slot("12:00", "13:45"), 10));
        assertDoesNotThrow(() -> bookings.create(ben.getId(), forum.getId(), slot("12:00", "13:30"), 10));
    }

    @Test
    void aStudentCannotBeInTwoRoomsAtOnce() {
        bookings.create(ada.getId(), study.getId(), slot("10:00", "11:00"), 2);
        BookingConflictException conflict = assertThrows(BookingConflictException.class,
                () -> bookings.create(ada.getId(), lab.getId(), slot("10:30", "11:30"), 2));
        assertEquals(ConflictType.STUDENT, conflict.getType());
    }

    @Test
    void cleanupTimeDoesNotBlockTheStudent() {
        bookings.create(ada.getId(), lab.getId(), slot("10:00", "11:00"), 2);
        assertDoesNotThrow(() -> bookings.create(ada.getId(), study.getId(), slot("11:00", "12:00"), 2));
    }

    @Test
    void exceedingTheRoomCapacityIsRejected() {
        assertThrows(InvalidBookingException.class,
                () -> bookings.create(ada.getId(), study.getId(), slot("10:00", "11:00"), 5));
    }

    @Test
    void aFourthUpcomingBookingIsRejected() {
        bookings.create(ada.getId(), study.getId(), slot("10:00", "11:00"), 2);
        bookings.create(ada.getId(), study.getId(), slot("12:00", "13:00"), 2);
        bookings.create(ada.getId(), study.getId(), slot("14:00", "15:00"), 2);
        assertThrows(InvalidBookingException.class,
                () -> bookings.create(ada.getId(), study.getId(), slot("16:00", "17:00"), 2));
    }

    @Test
    void aFinishedBookingNoLongerCountsTowardTheQuota() {
        bookings.create(ada.getId(), study.getId(), slot("10:00", "11:00"), 2);
        bookings.create(ada.getId(), study.getId(), slot("12:00", "13:00"), 2);
        bookings.create(ada.getId(), study.getId(), slot("14:00", "15:00"), 2);
        clock.set(TODAY.atTime(11, 0));
        assertDoesNotThrow(() -> bookings.create(ada.getId(), study.getId(), slot("16:00", "17:00"), 2));
    }

    @Test
    void bookingsOutsideOperatingHoursAreRejected() {
        assertThrows(InvalidBookingException.class, () -> bookings.create(
                ada.getId(), study.getId(), slot(TODAY.plusDays(1), "07:30", "08:30"), 2));
        assertThrows(InvalidBookingException.class,
                () -> bookings.create(ada.getId(), study.getId(), slot("19:00", "20:15"), 2));
    }

    @Test
    void aBookingMayEndAtClosingTimeEvenWhenCleanupFollows() {
        assertDoesNotThrow(() -> bookings.create(ada.getId(), forum.getId(), slot("18:00", "20:00"), 10));
    }

    @Test
    void bookingsInThePastOrTooFarAheadAreRejected() {
        assertThrows(InvalidBookingException.class,
                () -> bookings.create(ada.getId(), study.getId(), slot("08:00", "09:30"), 2));
        assertThrows(InvalidBookingException.class, () -> bookings.create(
                ada.getId(), study.getId(), slot(TODAY.plusDays(31), "10:00", "11:00"), 2));
        assertDoesNotThrow(() -> bookings.create(
                ada.getId(), study.getId(), slot(TODAY.plusDays(30), "10:00", "11:00"), 2));
    }

    @Test
    void aBookingShorterThanThirtyMinutesOrLongerThanTheRoomAllowsIsRejected() {
        assertThrows(InvalidBookingException.class,
                () -> bookings.create(ada.getId(), study.getId(), slot("10:00", "10:15"), 2));
        assertThrows(InvalidBookingException.class,
                () -> bookings.create(ada.getId(), study.getId(), slot("10:00", "12:15"), 2));
    }

    @Test
    void anInactiveStudentOrArchivedRoomIsRejected() {
        app.studentService().deactivate(ben.getId());
        assertThrows(InvalidBookingException.class,
                () -> bookings.create(ben.getId(), study.getId(), slot("10:00", "11:00"), 2));
        app.roomService().archive(lab.getId());
        assertThrows(InvalidBookingException.class,
                () -> bookings.create(ada.getId(), lab.getId(), slot("10:00", "11:00"), 2));
    }

    @Test
    void cancellingReleasesTheSlotAndTheQuota() {
        Booking booking = bookings.create(ada.getId(), lab.getId(), slot("10:00", "12:00"), 10);
        bookings.cancel(booking.getId());

        assertEquals(BookingStatus.CANCELLED, bookings.get(booking.getId()).getStatus());
        assertDoesNotThrow(() -> bookings.create(ben.getId(), lab.getId(), slot("10:00", "12:00"), 10));
        assertTrue(app.bookingRepository().findUpcomingByStudent(ada.getId(), NOW).isEmpty());
    }

    @Test
    void aFinishedOrCancelledBookingCannotBeCancelled() {
        Booking booking = bookings.create(ada.getId(), study.getId(), slot("10:00", "11:00"), 2);
        clock.set(TODAY.atTime(11, 0));
        assertThrows(InvalidBookingException.class, () -> bookings.cancel(booking.getId()));

        Booking later = bookings.create(ada.getId(), study.getId(), slot("14:00", "15:00"), 2);
        bookings.cancel(later.getId());
        assertThrows(InvalidBookingException.class, () -> bookings.cancel(later.getId()));
    }

    @Test
    void reschedulingMovesTheBookingAndFreesTheOldSlot() {
        Booking booking = bookings.create(ada.getId(), study.getId(), slot("10:00", "11:00"), 2);
        bookings.reschedule(booking.getId(), slot("15:00", "16:00"));

        assertEquals(slot("15:00", "16:00"), bookings.get(booking.getId()).getSlot());
        assertDoesNotThrow(() -> bookings.create(ben.getId(), study.getId(), slot("10:00", "11:00"), 2));
    }

    @Test
    void aBookingCanBeRescheduledOntoPartOfItsOwnSlot() {
        Booking booking = bookings.create(ada.getId(), lab.getId(), slot("10:00", "12:00"), 10);
        assertDoesNotThrow(() -> bookings.reschedule(booking.getId(), slot("11:00", "13:00")));
    }

    @Test
    void reschedulingDoesNotUseAnExtraQuotaSlot() {
        Booking first = bookings.create(ada.getId(), study.getId(), slot("10:00", "11:00"), 2);
        bookings.create(ada.getId(), study.getId(), slot("12:00", "13:00"), 2);
        bookings.create(ada.getId(), study.getId(), slot("14:00", "15:00"), 2);
        assertDoesNotThrow(() -> bookings.reschedule(first.getId(), slot("16:00", "17:00")));
    }

    @Test
    void aFailedRescheduleLeavesTheOriginalBookingUntouched() {
        Booking original = bookings.create(ada.getId(), study.getId(), slot("10:00", "11:00"), 2);
        bookings.create(ben.getId(), study.getId(), slot("13:00", "14:00"), 2);

        assertThrows(BookingConflictException.class,
                () -> bookings.reschedule(original.getId(), slot("13:30", "14:30")));
        assertThrows(InvalidBookingException.class,
                () -> bookings.reschedule(original.getId(), slot("19:30", "20:30")));

        Booking stored = bookings.get(original.getId());
        assertEquals(slot("10:00", "11:00"), stored.getSlot());
        assertEquals(BookingStatus.CONFIRMED, stored.getStatus());
    }

    @Test
    void dayAndRoomViewsListTheRightBookings() {
        Booking morning = bookings.create(ada.getId(), study.getId(), slot("10:00", "11:00"), 2);
        Booking cancelled = bookings.create(ben.getId(), study.getId(), slot("13:00", "14:00"), 2);
        bookings.cancel(cancelled.getId());
        bookings.create(ben.getId(), lab.getId(), slot(TODAY.plusDays(1), "10:00", "11:00"), 2);

        assertEquals(2, bookings.findOn(TODAY).size(), "the day view keeps cancelled bookings");
        assertEquals(List.of(morning), bookings.roomSchedule(study.getId(), TODAY));
        assertEquals(2, bookings.findUpcoming().size());
    }
}
