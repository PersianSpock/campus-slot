package com.campusslot.service;

import com.campusslot.exception.DuplicateEntityException;
import com.campusslot.exception.EntityNotFoundException;
import com.campusslot.exception.ValidationException;
import com.campusslot.model.Booking;
import com.campusslot.model.Student;
import com.campusslot.repository.BookingRepository;
import com.campusslot.repository.StudentRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/** Registers, edits, activates and searches students. */
public class StudentService {

    private final StudentRepository students;
    private final BookingRepository bookings;
    private final Clock clock;

    public StudentService(StudentRepository students, BookingRepository bookings, Clock clock) {
        this.students = students;
        this.bookings = bookings;
        this.clock = clock;
    }

    public Student register(String studentNo, String name, String email) {
        Student student = new Student(null, studentNo, name, email, true);
        if (students.findByStudentNo(student.getStudentNo()).isPresent()) {
            throw new DuplicateEntityException(
                    "Student number " + student.getStudentNo() + " is already registered.");
        }
        requireUniqueEmail(student.getEmail(), null);
        return students.save(student);
    }

    public Student update(long id, String name, String email) {
        Student student = get(id);
        student.updateDetails(name, email);
        requireUniqueEmail(student.getEmail(), id);
        students.update(student);
        return student;
    }

    /** Deactivates a student. Refused while the student still has upcoming bookings. */
    public void deactivate(long id) {
        Student student = get(id);
        int upcoming = bookings.findUpcomingByStudent(id, LocalDateTime.now(clock)).size();
        if (upcoming > 0) {
            throw new ValidationException(student.getName() + " has " + upcoming
                    + " upcoming booking(s). Cancel them before deactivating the account.");
        }
        student.deactivate();
        students.update(student);
    }

    public void activate(long id) {
        Student student = get(id);
        student.activate();
        students.update(student);
    }

    public Student get(long id) {
        return students.findById(id).orElseThrow(() -> new EntityNotFoundException("Student", id));
    }

    public List<Student> findAll() {
        return students.findAll();
    }

    public List<Student> findActive() {
        return students.findAll().stream().filter(Student::isActive).toList();
    }

    /** Students whose number, name or email contains {@code text}, ignoring case. */
    public List<Student> search(String text) {
        if (text == null || text.isBlank()) {
            return findAll();
        }
        String needle = text.trim().toLowerCase(Locale.ROOT);
        return students.findAll().stream()
                .filter(student -> student.getStudentNo().toLowerCase(Locale.ROOT).contains(needle)
                        || student.getName().toLowerCase(Locale.ROOT).contains(needle)
                        || student.getEmail().contains(needle))
                .toList();
    }

    /** Every booking the student has made, newest first. */
    public List<Booking> bookingHistory(long id) {
        return bookings.findByStudent(id);
    }

    private void requireUniqueEmail(String email, Long ownId) {
        students.findByEmail(email)
                .filter(existing -> !existing.getId().equals(ownId))
                .ifPresent(existing -> {
                    throw new DuplicateEntityException("The email " + email + " is already in use.");
                });
    }
}
