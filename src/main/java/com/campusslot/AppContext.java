package com.campusslot;

import com.campusslot.database.DatabaseInitializer;
import com.campusslot.database.DatabaseManager;
import com.campusslot.repository.BookingRepository;
import com.campusslot.repository.RoomRepository;
import com.campusslot.repository.SettingsRepository;
import com.campusslot.repository.StudentRepository;
import com.campusslot.repository.jdbc.JdbcBookingRepository;
import com.campusslot.repository.jdbc.JdbcRoomRepository;
import com.campusslot.repository.jdbc.JdbcSettingsRepository;
import com.campusslot.repository.jdbc.JdbcStudentRepository;
import com.campusslot.service.AnalyticsService;
import com.campusslot.service.BookingService;
import com.campusslot.service.BookingValidator;
import com.campusslot.service.DemoDataService;
import com.campusslot.service.RoomService;
import com.campusslot.service.SchedulingService;
import com.campusslot.service.SettingsService;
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
    private final AnalyticsService analyticsService;
    private final DemoDataService demoDataService;
    private final SettingsService settingsService;

    public AppContext(DatabaseManager database, Clock clock) {
        this.database = database;
        this.clock = clock;
        DatabaseInitializer initializer = new DatabaseInitializer(database);
        initializer.initialize();

        studentRepository = new JdbcStudentRepository(database);
        roomRepository = new JdbcRoomRepository(database);
        bookingRepository = new JdbcBookingRepository(database, studentRepository, roomRepository);
        SettingsRepository settingsRepository = new JdbcSettingsRepository(database);

        BookingValidator validator = new BookingValidator(bookingRepository, clock);
        studentService = new StudentService(studentRepository, bookingRepository, clock);
        roomService = new RoomService(roomRepository, bookingRepository, clock);
        bookingService = new BookingService(bookingRepository, studentRepository, roomRepository,
                validator, database, clock);
        schedulingService = new SchedulingService(roomRepository, validator);
        analyticsService = new AnalyticsService(bookingRepository, roomRepository, studentRepository, clock);
        demoDataService = new DemoDataService(initializer, studentRepository, roomRepository,
                bookingRepository, database, clock);
        settingsService = new SettingsService(settingsRepository);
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

    public AnalyticsService analyticsService() {
        return analyticsService;
    }

    public DemoDataService demoDataService() {
        return demoDataService;
    }

    public SettingsService settingsService() {
        return settingsService;
    }

    @Override
    public void close() {
        database.close();
    }
}
