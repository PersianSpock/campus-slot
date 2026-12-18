package com.campusslot.service;

import static com.campusslot.TestSupport.slot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.campusslot.AppContext;
import com.campusslot.TestSupport;
import com.campusslot.exception.DuplicateEntityException;
import com.campusslot.exception.ValidationException;
import com.campusslot.model.Room;
import com.campusslot.model.RoomType;
import com.campusslot.model.Student;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RoomServiceTest {

    private AppContext app;
    private RoomService rooms;

    @BeforeEach
    void setUp() {
        app = TestSupport.inMemoryApp(TestSupport.clock());
        rooms = app.roomService();
        rooms.create(RoomType.STUDY_ROOM, "Study 1", "Library", 4, List.of("Whiteboard"));
        rooms.create(RoomType.COMPUTER_LAB, "Lab A", "Turing", 24, List.of("Projector"));
        rooms.create(RoomType.CONFERENCE_ROOM, "Forum", "Turing", 40, List.of("Projector", "Video wall"));
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    @Test
    void aDuplicateRoomNameIsRejected() {
        assertThrows(DuplicateEntityException.class,
                () -> rooms.create(RoomType.STUDY_ROOM, "lab a", "Library", 4, List.of()));
    }

    @Test
    void roomsCanBeFilteredByTypeBuildingCapacityAndText() {
        assertEquals(1, rooms.search(new RoomFilter(null, RoomType.COMPUTER_LAB, null, null, false)).size());
        assertEquals(2, rooms.search(new RoomFilter(null, null, "Turing", null, false)).size());
        assertEquals(1, rooms.search(new RoomFilter(null, null, null, 30, false)).size());
        assertEquals(2, rooms.search(new RoomFilter("projector", null, null, null, false)).size());
        assertEquals(List.of("Library", "Turing"), rooms.buildings());
    }

    @Test
    void anArchivedRoomIsHiddenFromActiveSearchesButKeepsItsHistory() {
        Student ada = app.studentService().register("S1001", "Ada Park", "ada@campus.edu");
        Room study = rooms.search(new RoomFilter("Study 1", null, null, null, false)).get(0);
        long bookingId = app.bookingService()
                .create(ada.getId(), study.getId(), slot("10:00", "11:00"), 2).getId();

        assertThrows(ValidationException.class, () -> rooms.archive(study.getId()),
                "upcoming bookings block archiving");

        app.bookingService().cancel(bookingId);
        rooms.archive(study.getId());

        assertFalse(rooms.findActive().contains(study));
        assertEquals(3, rooms.search(new RoomFilter(null, null, null, null, true)).size());
        assertEquals("Study 1", app.bookingService().get(bookingId).getRoom().getName());
    }
}
