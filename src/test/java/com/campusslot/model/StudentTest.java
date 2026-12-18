package com.campusslot.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.campusslot.exception.ValidationException;
import org.junit.jupiter.api.Test;

class StudentTest {

    @Test
    void emailIsNormalised() {
        Student student = new Student(null, " S1001 ", " Ada Park ", " Ada.Park@Campus.edu ", true);
        assertEquals("S1001", student.getStudentNo());
        assertEquals("Ada Park", student.getName());
        assertEquals("ada.park@campus.edu", student.getEmail());
    }

    @Test
    void anInvalidEmailIsRejected() {
        assertThrows(ValidationException.class,
                () -> new Student(null, "S1001", "Ada Park", "not-an-email", true));
    }

    @Test
    void aBlankStudentNumberOrNameIsRejected() {
        assertThrows(ValidationException.class,
                () -> new Student(null, " ", "Ada Park", "ada@campus.edu", true));
        assertThrows(ValidationException.class,
                () -> new Student(null, "S1001", "", "ada@campus.edu", true));
    }
}
