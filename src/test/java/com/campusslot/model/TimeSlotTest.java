package com.campusslot.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.campusslot.exception.InvalidBookingException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class TimeSlotTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 15);

    private static TimeSlot slot(String start, String end) {
        return TimeSlot.of(DAY, LocalTime.parse(start), LocalTime.parse(end));
    }

    @Test
    void reportsItsDuration() {
        assertEquals(Duration.ofMinutes(90), slot("10:00", "11:30").duration());
    }

    @Test
    void rejectsAnEndThatIsNotAfterTheStart() {
        assertThrows(InvalidBookingException.class, () -> slot("11:00", "10:00"));
        assertThrows(InvalidBookingException.class, () -> slot("10:00", "10:00"));
    }

    @Test
    void rejectsTimesOffTheFifteenMinuteGrid() {
        assertThrows(InvalidBookingException.class, () -> slot("10:05", "11:00"));
        assertThrows(InvalidBookingException.class, () -> slot("10:00", "11:10"));
    }

    @Test
    void rejectsASlotThatSpansTwoDays() {
        LocalDateTime start = DAY.atTime(19, 0);
        assertThrows(InvalidBookingException.class, () -> new TimeSlot(start, start.plusDays(1)));
    }

    @Test
    void overlappingSlotsAreDetectedInBothDirections() {
        TimeSlot first = slot("10:00", "12:00");
        TimeSlot second = slot("11:00", "13:00");
        assertTrue(first.overlaps(second));
        assertTrue(second.overlaps(first));
    }

    @Test
    void aSlotInsideAnotherOverlapsIt() {
        assertTrue(slot("10:00", "14:00").overlaps(slot("11:00", "12:00")));
    }

    @Test
    void adjacentSlotsDoNotOverlap() {
        assertFalse(slot("10:00", "11:00").overlaps(slot("11:00", "12:00")));
        assertFalse(slot("11:00", "12:00").overlaps(slot("10:00", "11:00")));
    }

    @Test
    void extendingPushesOnlyTheEnd() {
        TimeSlot extended = slot("10:00", "11:00").extendedBy(Duration.ofMinutes(15));
        assertEquals(slot("10:00", "11:15"), extended);
    }

    @Test
    void startingAtKeepsTheDuration() {
        TimeSlot moved = slot("10:00", "11:30").startingAt(DAY.atTime(14, 15));
        assertEquals(slot("14:15", "15:45"), moved);
    }

    @Test
    void containsIncludesTheStartAndExcludesTheEnd() {
        TimeSlot slot = slot("10:00", "11:00");
        assertTrue(slot.contains(DAY.atTime(10, 0)));
        assertFalse(slot.contains(DAY.atTime(11, 0)));
    }
}
