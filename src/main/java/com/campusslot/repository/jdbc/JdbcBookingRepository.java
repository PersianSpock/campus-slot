package com.campusslot.repository.jdbc;

import com.campusslot.database.DatabaseManager;
import com.campusslot.exception.EntityNotFoundException;
import com.campusslot.model.Booking;
import com.campusslot.model.BookingStatus;
import com.campusslot.model.Room;
import com.campusslot.model.Student;
import com.campusslot.model.TimeSlot;
import com.campusslot.repository.BookingRepository;
import com.campusslot.repository.RoomRepository;
import com.campusslot.repository.StudentRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class JdbcBookingRepository extends JdbcRepository implements BookingRepository {

    private static final String SELECT = "SELECT id, student_id, room_id, start_time, end_time, "
            + "attendees, status, created_at FROM bookings";
    private static final String CONFIRMED = " AND status = 'CONFIRMED'";

    /** A booking row before its student and room references are resolved. */
    private record Row(long id, long studentId, long roomId, TimeSlot slot, int attendees,
                       BookingStatus status, LocalDateTime createdAt) {
    }

    private final StudentRepository students;
    private final RoomRepository rooms;

    public JdbcBookingRepository(DatabaseManager database, StudentRepository students,
                                 RoomRepository rooms) {
        super(database);
        this.students = students;
        this.rooms = rooms;
    }

    @Override
    public Booking save(Booking booking) {
        long id = insert("INSERT INTO bookings (student_id, room_id, start_time, end_time, attendees, "
                        + "status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                booking.getStudent().getId(), booking.getRoom().getId(), booking.getSlot().start(),
                booking.getSlot().end(), booking.getAttendees(), booking.getStatus().name(),
                booking.getCreatedAt());
        return booking.withId(id);
    }

    @Override
    public void update(Booking booking) {
        execute("UPDATE bookings SET start_time = ?, end_time = ?, status = ? WHERE id = ?",
                booking.getSlot().start(), booking.getSlot().end(), booking.getStatus().name(),
                booking.getId());
    }

    @Override
    public Optional<Booking> findById(long id) {
        return find(" WHERE id = ?", id).stream().findFirst();
    }

    @Override
    public List<Booking> findAll() {
        return find(" ORDER BY start_time DESC");
    }

    @Override
    public List<Booking> findByStudent(long studentId) {
        return find(" WHERE student_id = ? ORDER BY start_time DESC", studentId);
    }

    @Override
    public List<Booking> findConfirmedByRoomOn(long roomId, LocalDate date) {
        return find(" WHERE room_id = ? AND start_time >= ? AND start_time < ?" + CONFIRMED
                + " ORDER BY start_time", roomId, date.atStartOfDay(), date.plusDays(1).atStartOfDay());
    }

    @Override
    public List<Booking> findConfirmedByStudentOn(long studentId, LocalDate date) {
        return find(" WHERE student_id = ? AND start_time >= ? AND start_time < ?" + CONFIRMED
                + " ORDER BY start_time", studentId, date.atStartOfDay(),
                date.plusDays(1).atStartOfDay());
    }

    @Override
    public List<Booking> findUpcomingByStudent(long studentId, LocalDateTime now) {
        return find(" WHERE student_id = ? AND end_time > ?" + CONFIRMED + " ORDER BY start_time",
                studentId, now);
    }

    @Override
    public List<Booking> findUpcomingByRoom(long roomId, LocalDateTime now) {
        return find(" WHERE room_id = ? AND end_time > ?" + CONFIRMED + " ORDER BY start_time",
                roomId, now);
    }

    @Override
    public List<Booking> findUpcoming(LocalDateTime now) {
        return find(" WHERE end_time > ?" + CONFIRMED + " ORDER BY start_time", now);
    }

    @Override
    public List<Booking> findStartingBetween(LocalDateTime from, LocalDateTime to) {
        return find(" WHERE start_time >= ? AND start_time < ? ORDER BY start_time", from, to);
    }

    /** Runs the select with {@code clause} appended and resolves each row's references once. */
    private List<Booking> find(String clause, Object... params) {
        List<Row> rows = query(SELECT + clause, row -> new Row(
                row.getLong("id"),
                row.getLong("student_id"),
                row.getLong("room_id"),
                new TimeSlot(toDateTime(row.getString("start_time")),
                        toDateTime(row.getString("end_time"))),
                row.getInt("attendees"),
                BookingStatus.valueOf(row.getString("status")),
                toDateTime(row.getString("created_at"))), params);

        Map<Long, Student> studentCache = new HashMap<>();
        Map<Long, Room> roomCache = new HashMap<>();
        return rows.stream()
                .map(row -> Booking.restore(
                        row.id(),
                        studentCache.computeIfAbsent(row.studentId(), id -> students.findById(id)
                                .orElseThrow(() -> new EntityNotFoundException("Student", id))),
                        roomCache.computeIfAbsent(row.roomId(), id -> rooms.findById(id)
                                .orElseThrow(() -> new EntityNotFoundException("Room", id))),
                        row.slot(), row.attendees(), row.status(), row.createdAt()))
                .toList();
    }
}
