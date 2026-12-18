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

class StudentServiceTest {

    private AppContext app;
    private StudentService students;

    @BeforeEach
    void setUp() {
        app = TestSupport.inMemoryApp(TestSupport.clock());
        students = app.studentService();
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    @Test
    void aDuplicateStudentNumberIsRejected() {
        students.register("S1001", "Ada Park", "ada@campus.edu");
        assertThrows(DuplicateEntityException.class,
                () -> students.register("S1001", "Someone Else", "else@campus.edu"));
    }

    @Test
    void aDuplicateEmailIsRejectedIgnoringCase() {
        students.register("S1001", "Ada Park", "ada@campus.edu");
        assertThrows(DuplicateEntityException.class,
                () -> students.register("S1002", "Ada Clone", "ADA@campus.edu"));
    }

    @Test
    void aStudentCanKeepTheirOwnEmailWhenEdited() {
        Student ada = students.register("S1001", "Ada Park", "ada@campus.edu");
        students.update(ada.getId(), "Ada M. Park", "ada@campus.edu");
        assertEquals("Ada M. Park", students.get(ada.getId()).getName());
    }

    @Test
    void searchMatchesNumberNameAndEmail() {
        students.register("S1001", "Ada Park", "ada@campus.edu");
        students.register("S1002", "Ben Osei", "ben@campus.edu");
        assertEquals(1, students.search("osei").size());
        assertEquals(1, students.search("s1001").size());
        assertEquals(2, students.search("campus.edu").size());
        assertEquals(2, students.search(" ").size());
    }

    @Test
    void aStudentWithUpcomingBookingsCannotBeDeactivated() {
        Student ada = students.register("S1001", "Ada Park", "ada@campus.edu");
        Room room = app.roomService().create(RoomType.STUDY_ROOM, "Study 1", "Library", 4, List.of());
        long bookingId = app.bookingService()
                .create(ada.getId(), room.getId(), slot("10:00", "11:00"), 2).getId();

        assertThrows(ValidationException.class, () -> students.deactivate(ada.getId()));

        app.bookingService().cancel(bookingId);
        students.deactivate(ada.getId());
        assertFalse(students.get(ada.getId()).isActive());
        assertEquals(1, students.bookingHistory(ada.getId()).size(), "history is kept");
    }
}
