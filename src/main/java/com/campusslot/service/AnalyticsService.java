package com.campusslot.service;

import com.campusslot.exception.ValidationException;
import com.campusslot.model.Booking;
import com.campusslot.model.BookingPolicy;
import com.campusslot.model.Room;
import com.campusslot.model.Student;
import com.campusslot.repository.BookingRepository;
import com.campusslot.repository.RoomRepository;
import com.campusslot.repository.StudentRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Read-only statistics for the dashboard and the reports screen. */
public class AnalyticsService {

    private final BookingRepository bookings;
    private final RoomRepository rooms;
    private final StudentRepository students;
    private final Clock clock;

    public AnalyticsService(BookingRepository bookings, RoomRepository rooms,
                            StudentRepository students, Clock clock) {
        this.bookings = bookings;
        this.rooms = rooms;
        this.students = students;
        this.clock = clock;
    }

    public DashboardStats dashboard() {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        List<Room> activeRooms = activeRooms();
        List<Booking> confirmedToday = confirmedBetween(today, today);

        Set<Room> occupied = confirmedToday.stream()
                .filter(booking -> booking.blockedSlot().contains(now))
                .map(Booking::getRoom)
                .collect(Collectors.toSet());
        int available = (int) activeRooms.stream().filter(room -> !occupied.contains(room)).count();
        int activeStudents = (int) students.findAll().stream().filter(Student::isActive).count();

        return new DashboardStats(activeRooms.size(), activeStudents, available,
                confirmedToday.size(), utilization(confirmedToday, activeRooms, 1));
    }

    public ReportSummary summary(LocalDate from, LocalDate to) {
        List<Booking> all = bookingsBetween(from, to);
        List<Booking> confirmed = all.stream().filter(Booking::isConfirmed).toList();
        long cancelled = all.size() - confirmed.size();
        double cancellationRate = all.isEmpty() ? 0 : (double) cancelled / all.size();
        return new ReportSummary(all.size(), confirmed.size(), cancelled, cancellationRate,
                utilization(confirmed, activeRooms(), days(from, to)));
    }

    /** Usage of every active room, most frequently booked first. */
    public List<RoomUsage> roomUsage(LocalDate from, LocalDate to) {
        Map<Room, List<Booking>> byRoom = confirmedBetween(from, to).stream()
                .collect(Collectors.groupingBy(Booking::getRoom));
        long days = days(from, to);
        return activeRooms().stream()
                .map(room -> {
                    List<Booking> own = byRoom.getOrDefault(room, List.of());
                    return new RoomUsage(room, own.size(), bookedMinutes(own),
                            utilization(own, List.of(room), days));
                })
                .sorted(Comparator.comparingLong(RoomUsage::bookings).reversed()
                        .thenComparing(usage -> usage.room().getName(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** For each opening hour, the number of confirmed bookings that occupy part of it. */
    public SortedMap<Integer, Long> peakHours(LocalDate from, LocalDate to) {
        List<Booking> confirmed = confirmedBetween(from, to);
        return IntStream.range(BookingPolicy.OPENING.getHour(), BookingPolicy.CLOSING.getHour())
                .boxed()
                .collect(Collectors.toMap(Function.identity(),
                        hour -> confirmed.stream().filter(booking -> occupiesHour(booking, hour)).count(),
                        (a, b) -> a, TreeMap::new));
    }

    /** Utilization of the active rooms for each day in the range. */
    public SortedMap<LocalDate, Double> dailyUtilization(LocalDate from, LocalDate to) {
        List<Room> activeRooms = activeRooms();
        Map<LocalDate, List<Booking>> byDay = confirmedBetween(from, to).stream()
                .collect(Collectors.groupingBy(booking -> booking.getSlot().date()));
        return from.datesUntil(to.plusDays(1))
                .collect(Collectors.toMap(Function.identity(),
                        day -> utilization(byDay.getOrDefault(day, List.of()), activeRooms, 1),
                        (a, b) -> a, TreeMap::new));
    }

    private List<Booking> bookingsBetween(LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from)) {
            throw new ValidationException("The end date must not be before the start date.");
        }
        return bookings.findStartingBetween(from.atStartOfDay(), to.plusDays(1).atStartOfDay());
    }

    private List<Booking> confirmedBetween(LocalDate from, LocalDate to) {
        return bookingsBetween(from, to).stream().filter(Booking::isConfirmed).toList();
    }

    private List<Room> activeRooms() {
        return rooms.findAll().stream().filter(Room::isActive).toList();
    }

    private static long days(LocalDate from, LocalDate to) {
        return ChronoUnit.DAYS.between(from, to) + 1;
    }

    private static long bookedMinutes(List<Booking> confirmed) {
        return confirmed.stream().mapToLong(booking -> booking.getSlot().duration().toMinutes()).sum();
    }

    /** Booked minutes in the given rooms divided by the minutes those rooms were open. */
    private static double utilization(List<Booking> confirmed, List<Room> inRooms, long days) {
        long openMinutes = inRooms.size() * BookingPolicy.operatingMinutesPerDay() * days;
        if (openMinutes == 0) {
            return 0;
        }
        List<Booking> counted = confirmed.stream()
                .filter(booking -> inRooms.contains(booking.getRoom()))
                .toList();
        return (double) bookedMinutes(counted) / openMinutes;
    }

    private static boolean occupiesHour(Booking booking, int hour) {
        LocalDateTime hourStart = booking.getSlot().date().atTime(hour, 0);
        return booking.getSlot().start().isBefore(hourStart.plusHours(1))
                && booking.getSlot().end().isAfter(hourStart);
    }
}
