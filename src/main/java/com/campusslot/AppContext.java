package com.campusslot;

import com.campusslot.database.DatabaseInitializer;
import com.campusslot.database.DatabaseManager;
import com.campusslot.repository.BookingRepository;
import com.campusslot.repository.RoomRepository;
import com.campusslot.repository.StudentRepository;
import com.campusslot.repository.jdbc.JdbcBookingRepository;
import com.campusslot.repository.jdbc.JdbcRoomRepository;
import com.campusslot.repository.jdbc.JdbcStudentRepository;
import com.campusslot.service.BookingService;
import com.campusslot.service.BookingValidator;
import com.campusslot.service.RoomService;
import com.campusslot.service.SchedulingService;
import com.campusslot.service.StudentService;
import java.time.Clock;

/**
 * The composition root: builds the repositories and services once and hands every
 * service its dependencies through its constructor.
 */
public final class AppContext implements AutoCloseable {

    private final DatabaseManager database;
    private final Clock clock;
    private final StudentRepository studentRepository;
    private final RoomRepository roomRepository;
    private final BookingRepository bookingRepository;
    private final StudentService studentService;
    private final RoomService roomService;
    private final BookingService bookingService;
    private final SchedulingService schedulingService;

    public AppContext(DatabaseManager database, Clock clock) {
        this.database = database;
        this.clock = clock;
        new DatabaseInitializer(database).initialize();

        studentRepository = new JdbcStudentRepository(database);
        roomRepository = new JdbcRoomRepository(database);
        bookingRepository = new JdbcBookingRepository(database, studentRepository, roomRepository);

        BookingValidator validator = new BookingValidator(bookingRepository, clock);
        studentService = new StudentService(studentRepository, bookingRepository, clock);
        roomService = new RoomService(roomRepository, bookingRepository, clock);
        bookingService = new BookingService(bookingRepository, studentRepository, roomRepository,
                validator, database, clock);
        schedulingService = new SchedulingService(roomRepository, validator);
    }

    public DatabaseManager database() {
        return database;
    }

    public Clock clock() {
        return clock;
    }

    public StudentRepository studentRepository() {
        return studentRepository;
    }

    public RoomRepository roomRepository() {
        return roomRepository;
    }

    public BookingRepository bookingRepository() {
        return bookingRepository;
    }

    public StudentService studentService() {
        return studentService;
    }

    public RoomService roomService() {
        return roomService;
    }

    public BookingService bookingService() {
        return bookingService;
    }

    public SchedulingService schedulingService() {
        return schedulingService;
    }

    @Override
    public void close() {
        database.close();
    }
}
