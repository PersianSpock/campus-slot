package com.campusslot.service;

import com.campusslot.model.BookingPolicy;
import com.campusslot.model.Room;
import com.campusslot.model.Student;
import com.campusslot.model.TimeSlot;
import com.campusslot.repository.RoomRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The smart scheduling engine. When a request clashes with an existing booking it
 * proposes the earliest bookable slot in the requested room and in every other room
 * of the same type, ranked so that the least disruptive option comes first.
 */
public class SchedulingService {

    public static final int MAX_SUGGESTIONS = 5;

    /** Days searched for a free slot: the requested day and the one after it. */
    private static final int SEARCH_DAYS = 2;

    private static final Comparator<Suggestion> RANKING = Comparator
            .comparing(Suggestion::waitingTime)
            .thenComparingInt(Suggestion::excessCapacity)
            .thenComparing(suggestion -> suggestion.room().getName(), String.CASE_INSENSITIVE_ORDER);

    private final RoomRepository rooms;
    private final BookingValidator validator;

    public SchedulingService(RoomRepository rooms, BookingValidator validator) {
        this.rooms = rooms;
        this.validator = validator;
    }

    /**
     * Suggests alternatives to a request that cannot be booked as asked.
     *
     * @param ignoredBookingId the booking being rescheduled, or null for a new booking
     * @return at most {@link #MAX_SUGGESTIONS} bookable alternatives, best first; empty
     *         if nothing suitable is free within the search window
     */
    public List<Suggestion> suggestAlternatives(Student student, Room requestedRoom, TimeSlot requested,
                                                int attendees, Long ignoredBookingId) {
        return rooms.findAll().stream()
                .filter(Room::isActive)
                .filter(room -> room.type() == requestedRoom.type())
                .filter(room -> room.getCapacity() >= attendees)
                .map(room -> earliestSlot(student, room, requested, attendees, ignoredBookingId)
                        .map(slot -> new Suggestion(room, slot,
                                Duration.between(requested.start(), slot.start()),
                                room.getCapacity() - attendees)))
                .flatMap(Optional::stream)
                .sorted(RANKING)
                .limit(MAX_SUGGESTIONS)
                .toList();
    }

    /** The first slot of the requested length, at or after the requested start, that can be booked. */
    private Optional<TimeSlot> earliestSlot(Student student, Room room, TimeSlot requested,
                                            int attendees, Long ignoredBookingId) {
        return candidateStarts(requested)
                .map(requested::startingAt)
                .filter(slot -> validator.isBookable(student, room, slot, attendees, ignoredBookingId))
                .findFirst();
    }

    /** Every 15-minute start that lets the slot finish by closing time, across the search window. */
    private static Stream<LocalDateTime> candidateStarts(TimeSlot requested) {
        Duration length = requested.duration();
        return Stream.iterate(requested.date(), date -> date.plusDays(1))
                .limit(SEARCH_DAYS)
                .flatMap(date -> Stream
                        .iterate(date.atTime(BookingPolicy.OPENING),
                                start -> !start.plus(length).isAfter(date.atTime(BookingPolicy.CLOSING)),
                                start -> start.plusMinutes(TimeSlot.INCREMENT_MINUTES)))
                .filter(start -> !start.isBefore(requested.start()));
    }
}
