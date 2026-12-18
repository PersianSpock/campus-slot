package com.campusslot.model;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.campusslot.exception.InvalidBookingException;
import com.campusslot.exception.ValidationException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class RoomTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 15);

    private static Room room(RoomType type, int capacity) {
        return type.create(1L, "Room", "Main", capacity, true, List.of());
    }

    private static TimeSlot slot(String start, String end) {
        return TimeSlot.of(DAY, LocalTime.parse(start), LocalTime.parse(end));
    }

    @Test
    void eachTypeCreatesItsOwnSubclass() {
        assertInstanceOf(StudyRoom.class, room(RoomType.STUDY_ROOM, 4));
        assertInstanceOf(ComputerLab.class, room(RoomType.COMPUTER_LAB, 4));
        assertInstanceOf(ConferenceRoom.class, room(RoomType.CONFERENCE_ROOM, 4));
    }

    @Test
    void eachTypeHasItsOwnMaximumDurationAndCleanup() {
        assertEquals(Duration.ofHours(2), room(RoomType.STUDY_ROOM, 4).maxBookingDuration());
        assertEquals(Duration.ofHours(3), room(RoomType.COMPUTER_LAB, 4).maxBookingDuration());
        assertEquals(Duration.ofHours(4), room(RoomType.CONFERENCE_ROOM, 4).maxBookingDuration());
        assertEquals(Duration.ZERO, room(RoomType.STUDY_ROOM, 4).cleanupDuration());
        assertEquals(Duration.ofMinutes(15), room(RoomType.COMPUTER_LAB, 4).cleanupDuration());
        assertEquals(Duration.ofMinutes(30), room(RoomType.CONFERENCE_ROOM, 4).cleanupDuration());
    }

    @Test
    void blockedSlotIncludesCleanup() {
        TimeSlot booked = slot("10:00", "12:00");
        assertEquals(booked, room(RoomType.STUDY_ROOM, 4).blockedSlot(booked));
        assertEquals(slot("10:00", "12:15"), room(RoomType.COMPUTER_LAB, 4).blockedSlot(booked));
        assertEquals(slot("10:00", "12:30"), room(RoomType.CONFERENCE_ROOM, 4).blockedSlot(booked));
    }

    @Test
    void aBookingLongerThanTheTypeAllowsIsRejected() {
        Room study = room(RoomType.STUDY_ROOM, 4);
        assertDoesNotThrow(() -> study.validateBooking(slot("10:00", "12:00"), 2));
        assertThrows(InvalidBookingException.class,
                () -> study.validateBooking(slot("10:00", "12:15"), 2));
        assertDoesNotThrow(
                () -> room(RoomType.CONFERENCE_ROOM, 4).validateBooking(slot("10:00", "14:00"), 2));
    }

    @Test
    void attendeesMustFitTheRoom() {
        Room study = room(RoomType.STUDY_ROOM, 4);
        assertDoesNotThrow(() -> study.validateBooking(slot("10:00", "11:00"), 4));
        assertThrows(InvalidBookingException.class,
                () -> study.validateBooking(slot("10:00", "11:00"), 5));
        assertThrows(InvalidBookingException.class,
                () -> study.validateBooking(slot("10:00", "11:00"), 0));
    }

    @Test
    void invalidDetailsAreRejected() {
        assertThrows(ValidationException.class,
                () -> RoomType.STUDY_ROOM.create(null, " ", "Main", 4, true, List.of()));
        assertThrows(ValidationException.class,
                () -> RoomType.STUDY_ROOM.create(null, "S1", "Main", 0, true, List.of()));
    }

    @Test
    void equipmentIsTrimmedAndDeduplicatedIgnoringCase() {
        Room lab = RoomType.COMPUTER_LAB.create(
                null, "Lab", "Main", 20, true, List.of(" Projector ", "projector", "", "Whiteboard"));
        assertEquals(List.of("Projector", "Whiteboard"), List.copyOf(lab.getEquipment()));
    }
}
