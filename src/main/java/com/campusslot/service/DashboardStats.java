package com.campusslot.service;

/** The figures shown on the dashboard cards. */
public record DashboardStats(int activeRooms, int activeStudents, int roomsAvailableNow,
                             int bookingsToday, double utilizationToday) {
}
