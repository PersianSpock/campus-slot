package com.campusslot.model;

import com.campusslot.exception.InvalidBookingException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;

/**
 * An immutable half-open interval {@code [start, end)} within a single day.
 *
 * <p>Both ends lie on 15-minute boundaries. Because the interval is half-open, a slot
 * that ends at 10:00 does not overlap one that starts at 10:00.
 */
public record TimeSlot(LocalDateTime start, LocalDateTime end) implements Comparable<TimeSlot> {

    public static final int INCREMENT_MINUTES = 15;

    public TimeSlot {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        if (!end.isAfter(start)) {
            throw new InvalidBookingException("The end time must be after the start time.");
        }
        if (!start.toLocalDate().equals(end.toLocalDate())) {
            throw new InvalidBookingException("A booking must start and end on the same day.");
        }
        requireAligned(start);
        requireAligned(end);
    }

    public static TimeSlot of(LocalDate date, LocalTime start, LocalTime end) {
        return new TimeSlot(date.atTime(start), date.atTime(end));
    }

    public LocalDate date() {
        return start.toLocalDate();
    }

    public Duration duration() {
        return Duration.between(start, end);
    }

    public boolean overlaps(TimeSlot other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }

    public boolean contains(LocalDateTime moment) {
        return !moment.isBefore(start) && moment.isBefore(end);
    }

    /** Returns a slot with the same start whose end is pushed back by {@code extra}. */
    public TimeSlot extendedBy(Duration extra) {
        return extra.isZero() ? this : new TimeSlot(start, end.plus(extra));
    }

    /** Returns a slot of the same length that starts at {@code newStart}. */
    public TimeSlot startingAt(LocalDateTime newStart) {
        return new TimeSlot(newStart, newStart.plus(duration()));
    }

    @Override
    public int compareTo(TimeSlot other) {
        int byStart = start.compareTo(other.start);
        return byStart != 0 ? byStart : end.compareTo(other.end);
    }

    private static void requireAligned(LocalDateTime moment) {
        boolean aligned = moment.getMinute() % INCREMENT_MINUTES == 0
                && moment.getSecond() == 0
                && moment.getNano() == 0;
        if (!aligned) {
            throw new InvalidBookingException(
                    "Times must fall on " + INCREMENT_MINUTES + "-minute increments.");
        }
    }
}
