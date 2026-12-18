package com.campusslot.service;

/**
 * Headline figures for a reporting period.
 *
 * @param cancellationRate cancelled bookings as a fraction of all bookings, from 0 to 1
 * @param utilization      booked time as a fraction of opening time across active rooms
 */
public record ReportSummary(long totalBookings, long confirmedBookings, long cancelledBookings,
                            double cancellationRate, double utilization) {
}
