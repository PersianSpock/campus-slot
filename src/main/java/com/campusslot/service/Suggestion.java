package com.campusslot.service;

import com.campusslot.model.Room;
import com.campusslot.model.TimeSlot;
import java.time.Duration;

/**
 * An alternative the operator can book instead of a conflicting request.
 *
 * @param waitingTime    how much later than requested the slot starts
 * @param excessCapacity seats in the room beyond the number of attendees
 */
public record Suggestion(Room room, TimeSlot slot, Duration waitingTime, int excessCapacity) {
}
