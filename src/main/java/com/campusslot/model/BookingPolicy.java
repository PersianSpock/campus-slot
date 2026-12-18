package com.campusslot.model;

import com.campusslot.exception.InvalidBookingException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Campus-wide booking rules that apply to every room. */
public final class BookingPolicy {

    public static final LocalTime OPENING = LocalTime.of(8, 0);
    public static final LocalTime CLOSING = LocalTime.of(20, 0);
    public static final Duration MIN_DURATION = Duration.ofMinutes(30);
    public static final int MAX_UPCOMING_PER_STUDENT = 3;
    public static final int MAX_DAYS_AHEAD = 30;

    private BookingPolicy() {
    }

    /** Minutes the campus is open each day. */
    public static long operatingMinutesPerDay() {
        return Duration.between(OPENING, CLOSING).toMinutes();
    }

    /** Checks operating hours, minimum duration and the allowed booking window. */
    public static void validate(TimeSlot slot, LocalDateTime now) {
        if (slot.start().toLocalTime().isBefore(OPENING) || slot.end().toLocalTime().isAfter(CLOSING)) {
            throw new InvalidBookingException(
                    "Bookings must be between " + OPENING + " and " + CLOSING + ".");
        }
        if (slot.duration().compareTo(MIN_DURATION) < 0) {
            throw new InvalidBookingException(
                    "A booking must last at least " + MIN_DURATION.toMinutes() + " minutes.");
        }
        if (slot.start().isBefore(now)) {
            throw new InvalidBookingException("A booking cannot start in the past.");
        }
        if (slot.date().isAfter(now.toLocalDate().plusDays(MAX_DAYS_AHEAD))) {
            throw new InvalidBookingException(
                    "Bookings can be made at most " + MAX_DAYS_AHEAD + " days ahead.");
        }
    }
}
