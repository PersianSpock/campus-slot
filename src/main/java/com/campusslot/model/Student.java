package com.campusslot.model;

import com.campusslot.exception.ValidationException;
import java.util.Objects;
import java.util.regex.Pattern;

/** A student who can hold bookings. */
public final class Student {

    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");

    private final Long id;
    private final String studentNo;
    private String name;
    private String email;
    private boolean active;

    public Student(Long id, String studentNo, String name, String email, boolean active) {
        if (studentNo == null || studentNo.isBlank()) {
            throw new ValidationException("Student number is required.");
        }
        this.id = id;
        this.studentNo = studentNo.trim();
        this.active = active;
        updateDetails(name, email);
    }

    public void updateDetails(String name, String email) {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Student name is required.");
        }
        if (email == null || !EMAIL.matcher(email.trim()).matches()) {
            throw new ValidationException("A valid email address is required.");
        }
        this.name = name.trim();
        this.email = email.trim().toLowerCase();
    }

    public void activate() {
        active = true;
    }

    public void deactivate() {
        active = false;
    }

    public Long getId() {
        return id;
    }

    public String getStudentNo() {
        return studentNo;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public boolean isActive() {
        return active;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Student student && id != null && id.equals(student.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return name + " (" + studentNo + ")";
    }
}
