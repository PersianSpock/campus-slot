package com.campusslot.service;

import static com.campusslot.TestSupport.TODAY;
import static com.campusslot.TestSupport.slot;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.campusslot.AppContext;
import com.campusslot.TestSupport;
import com.campusslot.exception.BookingConflictException;
import com.campusslot.model.Room;
import com.campusslot.model.RoomType;
import com.campusslot.model.Student;
import com.campusslot.model.TimeSlot;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SchedulingServiceTest {

    private AppContext app;
    private SchedulingService scheduling;
    private Student ada;
    private Student ben;

    @BeforeEach
    void setUp() {
        app = TestSupport.inMemoryApp(TestSupport.clock());
        scheduling = app.schedulingService();
        ada = app.studentService().register("S1001", "Ada Park", "ada@campus.edu");
        ben = app.studentService().register("S1002", "Ben Osei", "ben@campus.edu");
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    private Room room(RoomType type, String name, int capacity) {
        return app.roomService().create(type, name, "Turing", capacity, List.of());
    }

    private static List<String> describe(List<Suggestion> suggestions) {
        return suggestions.stream()
                .map(s -> s.room().getName() + " " + s.slot().start().toLocalTime()
                        + "-" + s.slot().end().toLocalTime())
                .toList();
    }

    @Test
    void anUnavailableLabYieldsOtherLabsFirstThenTheSameLabAfterCleanup() {
        Room labA = room(RoomType.COMPUTER_LAB, "Lab A", 20);
        room(RoomType.COMPUTER_LAB, "Lab B", 24);
        room(RoomType.COMPUTER_LAB, "Lab C", 30);
        TimeSlot requested = slot("10:00", "12:00");
        app.bookingService().create(ada.getId(), labA.getId(), requested, 15);

        assertThrows(BookingConflictException.class,
                () -> app.bookingService().create(ben.getId(), labA.getId(), requested, 15));

        List<Suggestion> suggestions = scheduling.suggestAlternatives(ben, labA, requested, 15, null);
        assertEquals(List.of("Lab B 10:00-12:00", "Lab C 10:00-12:00", "Lab A 12:15-14:15"),
                describe(suggestions));
        assertEquals(Duration.ZERO, suggestions.get(0).waitingTime());
        assertEquals(Duration.ofMinutes(135), suggestions.get(2).waitingTime());
    }

    @Test
    void amongRoomsFreeAtTheSameTimeTheTightestFitRanksFirst() {
        Room taken = room(RoomType.STUDY_ROOM, "Study 1", 6);
        room(RoomType.STUDY_ROOM, "Study 2", 12);
        room(RoomType.STUDY_ROOM, "Study 3", 4);
        room(RoomType.STUDY_ROOM, "Study 4", 8);
        TimeSlot requested = slot("10:00", "11:00");
        app.bookingService().create(ada.getId(), taken.getId(), requested, 4);

        List<Suggestion> suggestions = scheduling.suggestAlternatives(ben, taken, requested, 4, null);
        assertEquals(List.of("Study 3 10:00-11:00", "Study 4 10:00-11:00", "Study 2 10:00-11:00",
                "Study 1 11:00-12:00"), describe(suggestions));
        assertEquals(0, suggestions.get(0).excessCapacity());
    }

    @Test
    void roomsOfAnotherTypeOrTooSmallOrArchivedAreNeverSuggested() {
        Room taken = room(RoomType.STUDY_ROOM, "Study 1", 6);
        room(RoomType.STUDY_ROOM, "Tiny", 2);
        room(RoomType.COMPUTER_LAB, "Lab A", 20);
        Room archived = room(RoomType.STUDY_ROOM, "Closed", 6);
        app.roomService().archive(archived.getId());
        TimeSlot requested = slot("10:00", "11:00");
        app.bookingService().create(ada.getId(), taken.getId(), requested, 4);

        List<Suggestion> suggestions = scheduling.suggestAlternatives(ben, taken, requested, 4, null);
        assertEquals(List.of("Study 1 11:00-12:00"), describe(suggestions));
    }

    @Test
    void whenTheStudentIsTheConflictEverySuggestionStartsAfterTheirBookingEnds() {
        Room study1 = room(RoomType.STUDY_ROOM, "Study 1", 4);
        Room study2 = room(RoomType.STUDY_ROOM, "Study 2", 4);
        app.bookingService().create(ada.getId(), study1.getId(), slot("10:00", "11:30"), 2);
        TimeSlot requested = slot("10:30", "11:30");

        List<Suggestion> suggestions = scheduling.suggestAlternatives(ada, study2, requested, 2, null);
        assertEquals(List.of("Study 1 11:30-12:30", "Study 2 11:30-12:30"), describe(suggestions));
    }

    @Test
    void everySuggestionCanActuallyBeBooked() {
        Room labA = room(RoomType.COMPUTER_LAB, "Lab A", 20);
        room(RoomType.COMPUTER_LAB, "Lab B", 20);
        TimeSlot requested = slot("10:00", "12:00");
        app.bookingService().create(ada.getId(), labA.getId(), requested, 10);

        Suggestion best = scheduling.suggestAlternatives(ben, labA, requested, 10, null).get(0);
        assertDoesNotThrow(() -> app.bookingService()
                .create(ben.getId(), best.room().getId(), best.slot(), 10));
    }

    @Test
    void aFullDayRollsTheSuggestionOverToTheNextMorning() {
        Room study = room(RoomType.STUDY_ROOM, "Study 1", 4);
        fillDay(study, TODAY, 0);
        TimeSlot requested = slot("16:00", "18:00");

        List<Suggestion> suggestions = scheduling.suggestAlternatives(ben, study, requested, 2, null);
        assertEquals(1, suggestions.size());
        assertEquals(slot(TODAY.plusDays(1), "08:00", "10:00"), suggestions.get(0).slot());
    }

    @Test
    void noSuggestionsAreReturnedWhenNothingIsFreeInTheSearchWindow() {
        Room study = room(RoomType.STUDY_ROOM, "Study 1", 4);
        fillDay(study, TODAY, 0);
        fillDay(study, TODAY.plusDays(1), 2);

        assertTrue(scheduling.suggestAlternatives(ben, study, slot("10:00", "12:00"), 2, null).isEmpty());
    }

    @Test
    void atMostFiveSuggestionsAreReturned() {
        Room taken = room(RoomType.STUDY_ROOM, "Study 0", 4);
        IntStream.rangeClosed(1, 7).forEach(i -> room(RoomType.STUDY_ROOM, "Study " + i, 4));
        TimeSlot requested = slot("10:00", "11:00");
        app.bookingService().create(ada.getId(), taken.getId(), requested, 2);

        assertEquals(SchedulingService.MAX_SUGGESTIONS,
                scheduling.suggestAlternatives(ben, taken, requested, 2, null).size());
    }

    /** Books the room from 10:00 to 20:00 using two throwaway students, three bookings each at most. */
    private void fillDay(Room room, LocalDate date, int studentOffset) {
        String[][] slots = {{"10:00", "12:00"}, {"12:00", "14:00"}, {"14:00", "16:00"},
                {"16:00", "18:00"}, {"18:00", "20:00"}, {"08:00", "10:00"}};
        for (int i = 0; i < slots.length; i++) {
            if (date.equals(TODAY) && slots[i][0].equals("08:00")) {
                continue; // 08:00 today is already in the past for the test clock
            }
            int owner = studentOffset + i / 3;
            String number = "F" + owner;
            Student filler = app.studentRepository().findByStudentNo(number).orElseGet(() ->
                    app.studentService().register(number, "Filler " + owner, "f" + owner + "@campus.edu"));
            app.bookingService().create(filler.getId(), room.getId(), slot(date, slots[i][0], slots[i][1]), 2);
        }
    }
}
