package com.campusslot.service;

import com.campusslot.database.DatabaseInitializer;
import com.campusslot.model.Booking;
import com.campusslot.model.BookingPolicy;
import com.campusslot.model.BookingStatus;
import com.campusslot.model.Room;
import com.campusslot.model.RoomType;
import com.campusslot.model.Student;
import com.campusslot.model.TimeSlot;
import com.campusslot.repository.BookingRepository;
import com.campusslot.repository.RoomRepository;
import com.campusslot.repository.StudentRepository;
import com.campusslot.repository.TransactionRunner;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Replaces the contents of the database with fictional demonstration data: rooms,
 * students, three weeks of booking history and a week of upcoming bookings.
 *
 * <p>History is written straight to the repositories, because the booking engine
 * rightly refuses bookings in the past. The generator still honours every other rule.
 */
public class DemoDataService {

    private static final int DAYS_OF_HISTORY = 21;
    private static final int DAYS_AHEAD = 6;
    private static final int ATTEMPTS_PER_DAY = 26;
    private static final double CANCELLED_SHARE = 0.12;
    private static final long SEED = 42;

    private record RoomSpec(RoomType type, String name, String building, int capacity,
                            List<String> equipment) {
    }

    private static final List<RoomSpec> ROOMS = List.of(
            new RoomSpec(RoomType.STUDY_ROOM, "Study Pod 1", "Library", 4, List.of("Whiteboard")),
            new RoomSpec(RoomType.STUDY_ROOM, "Study Pod 2", "Library", 4, List.of("Whiteboard")),
            new RoomSpec(RoomType.STUDY_ROOM, "Study Room 3", "Library", 6, List.of("Whiteboard", "Display")),
            new RoomSpec(RoomType.STUDY_ROOM, "Study Room 4", "Library", 8, List.of("Display")),
            new RoomSpec(RoomType.STUDY_ROOM, "Reading Room", "Library", 10, List.of()),
            new RoomSpec(RoomType.COMPUTER_LAB, "Lab A", "Turing Building", 20, List.of("Projector", "Workstations")),
            new RoomSpec(RoomType.COMPUTER_LAB, "Lab B", "Turing Building", 24, List.of("Projector", "Workstations")),
            new RoomSpec(RoomType.COMPUTER_LAB, "Lab C", "Turing Building", 30, List.of("Projector", "Workstations", "3D printer")),
            new RoomSpec(RoomType.COMPUTER_LAB, "Data Lab", "Turing Building", 16, List.of("Workstations", "GPU cluster access")),
            new RoomSpec(RoomType.CONFERENCE_ROOM, "Boardroom", "Hopper Hall", 12, List.of("Video conferencing", "Display")),
            new RoomSpec(RoomType.CONFERENCE_ROOM, "Seminar Suite", "Hopper Hall", 25, List.of("Projector", "Microphones")),
            new RoomSpec(RoomType.CONFERENCE_ROOM, "Forum", "Hopper Hall", 40, List.of("Projector", "Microphones", "Video wall")));

    private static final List<String> STUDENT_NAMES = List.of(
            "Ada Park", "Ben Osei", "Clara Jensen", "Dev Malhotra", "Elena Rossi", "Farid Haddad",
            "Grace Nakamura", "Hugo Lindqvist", "Imani Okafor", "Jonas Weber", "Keiko Tanaka",
            "Liam Byrne", "Maya Castillo", "Noor Rahman", "Oskar Nowak", "Priya Desai");

    private final DatabaseInitializer initializer;
    private final StudentRepository students;
    private final RoomRepository rooms;
    private final BookingRepository bookings;
    private final TransactionRunner transactions;
    private final Clock clock;

    public DemoDataService(DatabaseInitializer initializer, StudentRepository students,
                           RoomRepository rooms, BookingRepository bookings,
                           TransactionRunner transactions, Clock clock) {
        this.initializer = initializer;
        this.students = students;
        this.rooms = rooms;
        this.bookings = bookings;
        this.transactions = transactions;
        this.clock = clock;
    }

    /** Deletes all existing data and loads the demonstration data set. */
    public void load() {
        transactions.inTransaction(() -> {
            initializer.clearAllData();
            List<Room> savedRooms = ROOMS.stream()
                    .map(spec -> rooms.save(spec.type().create(null, spec.name(), spec.building(),
                            spec.capacity(), true, spec.equipment())))
                    .toList();
            List<Student> savedStudents = new ArrayList<>();
            for (int i = 0; i < STUDENT_NAMES.size(); i++) {
                String name = STUDENT_NAMES.get(i);
                String email = name.toLowerCase().replace(' ', '.') + "@campus.example";
                savedStudents.add(students.save(new Student(null, "S" + (2001 + i), name, email, true)));
            }
            generateBookings(savedStudents, savedRooms);
            return null;
        });
    }

    private void generateBookings(List<Student> allStudents, List<Room> allRooms) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        Random random = new Random(SEED);
        List<Booking> accepted = new ArrayList<>();

        for (int offset = -DAYS_OF_HISTORY; offset <= DAYS_AHEAD; offset++) {
            LocalDate date = today.plusDays(offset);
            for (int attempt = 0; attempt < ATTEMPTS_PER_DAY; attempt++) {
                Student student = allStudents.get(random.nextInt(allStudents.size()));
                Room room = allRooms.get(random.nextInt(allRooms.size()));
                TimeSlot slot = randomSlot(date, room, random);
                int attendees = 1 + random.nextInt(room.getCapacity());
                boolean cancelled = random.nextDouble() < CANCELLED_SHARE;

                if (slot == null || !fits(accepted, student, room, slot, now)) {
                    continue;
                }
                LocalDateTime createdAt = slot.start().minusDays(2).isBefore(now)
                        ? slot.start().minusDays(2) : now;
                Booking booking = Booking.restore(null, student, room, slot, attendees,
                        cancelled ? BookingStatus.CANCELLED : BookingStatus.CONFIRMED, createdAt);
                accepted.add(bookings.save(booking));
            }
        }
    }

    /** A slot on the 15-minute grid within opening hours, busiest around midday; null if it overruns. */
    private static TimeSlot randomSlot(LocalDate date, Room room, Random random) {
        int openingMinute = BookingPolicy.OPENING.toSecondOfDay() / 60;
        int closingMinute = BookingPolicy.CLOSING.toSecondOfDay() / 60;
        int steps = (closingMinute - openingMinute) / TimeSlot.INCREMENT_MINUTES;
        int startStep = (int) Math.round(steps * 0.42 + random.nextGaussian() * steps * 0.22);
        int maxSteps = (int) (room.maxBookingDuration().toMinutes() / TimeSlot.INCREMENT_MINUTES);
        int lengthSteps = 2 + random.nextInt(maxSteps - 1);
        if (startStep < 0 || startStep + lengthSteps > steps) {
            return null;
        }
        LocalDateTime start = date.atTime(BookingPolicy.OPENING)
                .plusMinutes((long) startStep * TimeSlot.INCREMENT_MINUTES);
        return new TimeSlot(start, start.plusMinutes((long) lengthSteps * TimeSlot.INCREMENT_MINUTES));
    }

    /** Applies the clash and quota rules against the bookings generated so far. */
    private static boolean fits(List<Booking> accepted, Student student, Room room, TimeSlot slot,
                                LocalDateTime now) {
        boolean clashes = accepted.stream().anyMatch(existing ->
                (existing.getRoom().equals(room) && existing.blocksRoomFor(slot))
                        || (existing.getStudent().equals(student) && existing.occupiesStudentDuring(slot)));
        if (clashes) {
            return false;
        }
        if (!slot.end().isAfter(now)) {
            return true;
        }
        long upcoming = accepted.stream()
                .filter(existing -> existing.getStudent().equals(student) && existing.isUpcoming(now))
                .count();
        return upcoming < BookingPolicy.MAX_UPCOMING_PER_STUDENT;
    }
}
