package com.campusslot.service;

import com.campusslot.model.Room;

/**
 * How much one room was used in a reporting period.
 *
 * @param bookings      confirmed bookings that started in the period
 * @param bookedMinutes total length of those bookings, cleanup excluded
 * @param utilization   booked time as a fraction of opening time, from 0 to 1
 */
public record RoomUsage(Room room, long bookings, long bookedMinutes, double utilization) {
}
