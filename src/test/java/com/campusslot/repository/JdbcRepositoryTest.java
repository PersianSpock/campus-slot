package com.campusslot.repository;

import static com.campusslot.TestSupport.NOW;
import static com.campusslot.TestSupport.TODAY;
import static com.campusslot.TestSupport.slot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.campusslot.AppContext;
import com.campusslot.TestSupport;
import com.campusslot.database.DatabaseManager;
import com.campusslot.exception.DataAccessException;
import com.campusslot.model.Booking;
import com.campusslot.model.BookingStatus;
import com.campusslot.model.ComputerLab;
import com.campusslot.model.Room;
import com.campusslot.model.RoomType;
import com.campusslot.model.Student;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JdbcRepositoryTest {

    private AppContext app;

    @BeforeEach
    void setUp() {
        app = TestSupport.inMemoryApp(TestSupport.clock());
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    private Student savedStudent() {
        return app.studentRepository().save(new Student(null, "S1001", "Ada Park", "ada@campus.edu", true));
    }

    private Room savedLab() {
        return app.roomRepository().save(RoomType.COMPUTER_LAB.create(
                null, "Lab A", "Turing", 20, true, List.of("Projector", "Whiteboard")));
    }

    @Test
    void aSavedStudentGetsAnIdAndCanBeFoundByNumber() {
        Student saved = savedStudent();
        assertTrue(saved.getId() > 0);
        assertEquals("Ada Park", app.studentRepository().findByStudentNo("S1001").orElseThrow().getName());
    }

    @Test
    void theDatabaseRejectsADuplicateStudentNumber() {
        savedStudent();
        assertThrows(DataAccessException.class, () -> app.studentRepository()
                .save(new Student(null, "S1001", "Other", "other@campus.edu", true)));
    }

    @Test
    void aRoomIsRestoredAsItsSubclassWithItsEquipment() {
        Room loaded = app.roomRepository().findById(savedLab().getId()).orElseThrow();
        assertInstanceOf(ComputerLab.class, loaded);
        assertEquals(List.of("Projector", "Whiteboard"), List.copyOf(loaded.getEquipment()));
    }

    @Test
    void updatingARoomReplacesItsEquipment() {
        Room lab = savedLab();
        lab.replaceEquipment(List.of("3D printer"));
        app.roomRepository().update(lab);
        assertEquals(List.of("3D printer"),
                List.copyOf(app.roomRepository().findById(lab.getId()).orElseThrow().getEquipment()));
    }

    @Test
    void aBookingRoundTripsWithItsStudentRoomAndSlot() {
        Booking saved = app.bookingRepository()
                .save(Booking.create(savedStudent(), savedLab(), slot("10:00", "12:00"), 12, NOW));
        Booking loaded = app.bookingRepository().findById(saved.getId()).orElseThrow();
        assertEquals("Ada Park", loaded.getStudent().getName());
        assertEquals("Lab A", loaded.getRoom().getName());
        assertEquals(slot("10:00", "12:00"), loaded.getSlot());
        assertEquals(12, loaded.getAttendees());
        assertEquals(BookingStatus.CONFIRMED, loaded.getStatus());
        assertEquals(NOW, loaded.getCreatedAt());
    }

    @Test
    void aBookingCannotReferenceAMissingRoom() {
        Student student = savedStudent();
        Room unsaved = RoomType.STUDY_ROOM.create(999L, "Ghost", "Nowhere", 4, true, List.of());
        assertThrows(DataAccessException.class, () -> app.bookingRepository()
                .save(Booking.create(student, unsaved, slot("10:00", "11:00"), 2, NOW)));
    }

    @Test
    void dayQueriesReturnOnlyConfirmedBookingsOfThatDay() {
        Student student = savedStudent();
        Room lab = savedLab();
        Booking today = app.bookingRepository()
                .save(Booking.create(student, lab, slot("10:00", "11:00"), 5, NOW));
        Booking cancelled = app.bookingRepository()
                .save(Booking.create(student, lab, slot("13:00", "14:00"), 5, NOW));
        cancelled.cancel();
        app.bookingRepository().update(cancelled);
        app.bookingRepository().save(
                Booking.create(student, lab, slot(TODAY.plusDays(1), "10:00", "11:00"), 5, NOW));

        assertEquals(List.of(today), app.bookingRepository().findConfirmedByRoomOn(lab.getId(), TODAY));
        assertEquals(2, app.bookingRepository().findUpcomingByStudent(student.getId(), NOW).size());
    }

    @Test
    void dataSurvivesAnApplicationRestart(@TempDir Path folder) {
        Path file = folder.resolve("campusslot.db");
        long bookingId;
        try (AppContext first = new AppContext(DatabaseManager.forFile(file), TestSupport.clock())) {
            Student student = first.studentService().register("S2001", "Ben Osei", "ben@campus.edu");
            Room room = first.roomService().create(RoomType.STUDY_ROOM, "Study 1", "Library", 4, List.of());
            bookingId = first.bookingService()
                    .create(student.getId(), room.getId(), slot("10:00", "11:00"), 2).getId();
        }
        try (AppContext second = new AppContext(DatabaseManager.forFile(file), TestSupport.clock())) {
            Booking booking = second.bookingService().get(bookingId);
            assertEquals("Ben Osei", booking.getStudent().getName());
            assertEquals("Study 1", booking.getRoom().getName());
        }
    }

    @Test
    void aFailedTransactionIsRolledBack() {
        assertThrows(IllegalStateException.class, () -> app.database().inTransaction(() -> {
            savedStudent();
            throw new IllegalStateException("boom");
        }));
        assertTrue(app.studentRepository().findAll().isEmpty());
    }

    @Test
    void aBackupIsAStandaloneCopyOfTheDatabase(@TempDir Path folder) {
        savedStudent();
        Path backup = folder.resolve("backup.db");
        app.database().backupTo(backup);
        assertTrue(Files.exists(backup));
        try (AppContext restored = new AppContext(DatabaseManager.forFile(backup), TestSupport.clock())) {
            assertFalse(restored.studentRepository().findAll().isEmpty());
        }
    }
}
