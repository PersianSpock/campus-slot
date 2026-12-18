# CampusSlot requirements

CampusSlot is a single-operator desktop application for booking university rooms.
There is no authentication, no network access and no external API.

## Modules

| ID  | Module             | Summary |
|-----|--------------------|---------|
| M01 | Dashboard          | Room and student totals, rooms free right now, today's bookings, utilization, upcoming reservations, quick booking |
| M02 | Room management    | Create, edit, archive, restore and search rooms; filter by type, building and capacity; equipment; per-room schedule |
| M03 | Student management | Register, edit, search, activate and deactivate students; booking history |
| M04 | Booking management | Create, reschedule and cancel bookings; daily calendar; booking history |
| M05 | Smart scheduling   | Ranked alternative slots and rooms when a request conflicts |
| M06 | Reports            | Most booked rooms, peak hours, utilization, cancellation rate, date range, CSV export |
| M07 | Settings           | Light or dark theme, database backup, demonstration data |

## Room types

| Type            | Maximum booking | Cleanup after booking |
|-----------------|-----------------|-----------------------|
| Study room      | 2 hours         | none                  |
| Computer lab    | 3 hours         | 15 minutes            |
| Conference room | 4 hours         | 30 minutes            |

The limits are fixed per type and a room's type cannot change after creation.

## Booking rules

1. A booking starts and ends on the same day, on 15-minute boundaries.
2. A booking lies within operating hours, 08:00 to 20:00, every day of the week.
3. A booking lasts at least 30 minutes and at most the room type's maximum.
4. A booking cannot start in the past or more than 30 days ahead.
5. The attendee count is at least 1 and at most the room's capacity.
6. The student and the room must both be active.
7. A student holds at most three upcoming bookings. A booking is *upcoming* while it is
   confirmed and has not ended, so a booking in progress counts. Rescheduling does not
   use an extra slot.
8. A student cannot hold two overlapping bookings. Cleanup time does not block the student.
9. Two bookings of the same room cannot overlap, including the cleanup period after each.
   Back-to-back bookings are allowed where the cleanup period is zero.
10. Cleanup does not count toward the maximum duration and may run past 20:00.

## Booking lifecycle

- Stored statuses are `CONFIRMED` and `CANCELLED`. "Completed" is derived: a confirmed
  booking whose end time has passed.
- Only an upcoming booking can be cancelled or rescheduled.
- Rescheduling validates the new slot against every rule, ignoring the booking itself.
  If validation fails the original booking is unchanged.
- Cancelling releases the slot immediately.

## Archiving and deactivation

- A room with upcoming bookings cannot be archived, and a student with upcoming bookings
  cannot be deactivated. The operator cancels those bookings first.
- Archived rooms and inactive students keep their booking history.

## Smart scheduling

Suggestions are produced only when a request fails because of a conflict (rule 8 or 9).
Other failures, such as the quota or an inactive student, return a plain error.

1. Candidate rooms are the requested room plus every active room of the same type.
2. For each candidate the engine finds its earliest slot of the requested duration that
   starts at or after the requested start and passes every booking rule. The search
   covers the rest of the requested day and the whole following day.
3. Candidates are ranked by waiting time, then by excess capacity (capacity minus
   attendees), then by room name.
4. The top five are returned. The operator can confirm one.

When the conflict is the student's own overlapping booking, no room is free for them at
the requested time, so every suggestion is a later slot.

## Analytics definitions

- **Utilization** = confirmed booked minutes / (active rooms x 720 minutes x days in range).
  Cleanup time and cancelled bookings are excluded.
- **Cancellation rate** = cancelled bookings / all bookings starting in the range.
- **Peak hours** = number of confirmed bookings occupying each hour from 08:00 to 19:00.

## Preferences

- The theme is `LIGHT` or `DARK`. Choosing one applies to every window at once and is
  saved in the database, so it is restored at the next start. A missing or unrecognised
  stored value means `LIGHT`.
- Loading demonstration data replaces rooms, students and bookings but keeps preferences.

## Data

- SQLite database file, created automatically on first start.
- Timestamps are stored as local ISO-8601 text (`yyyy-MM-ddTHH:mm:ss`) in one timezone.
- Student number and email are unique. Room name is unique.
- Foreign keys are enforced. Room overlap cannot be expressed as an SQLite constraint,
  so the service checks and writes inside one transaction.
