# CampusSlot

A desktop application for booking university rooms. Search rooms, make and manage
reservations, and get ranked alternatives whenever the requested slot is taken.

Built with Java 21, JavaFX, SQLite (JDBC), Maven and JUnit 5.

![Dashboard](docs/screenshots/dashboard.png)

**Demo video:** [docs/video/campusslot-demo.mp4](docs/video/campusslot-demo.mp4) (2 min 15 s)

## Features

- **Rooms**: create, edit, archive and search rooms; filter by type, building and
  capacity; manage equipment; view a room's daily schedule.
- **Students**: register and edit students with a unique student number and email;
  search; activate and deactivate; view booking history.
- **Bookings**: create, reschedule and cancel bookings; daily calendar showing free,
  reserved and cleanup time; full history.
- **Smart scheduling**: when a request clashes, CampusSlot finds the earliest free slot
  in the same room and in other suitable rooms, ranks them by waiting time and spare
  capacity, and lets you book one in a click.
- **Reports**: most booked rooms, peak hours, utilization, cancellation rate, date
  range filter and CSV export.
- **Settings**: light or dark theme (applied instantly and remembered), database backup and
  loading of demonstration data.

![Smart suggestions](docs/screenshots/smart-suggestions.png)

![Dark theme](docs/screenshots/dashboard-dark.png)

### Room types

| Type            | Maximum booking | Cleanup after booking |
|-----------------|-----------------|-----------------------|
| Study room      | 2 hours         | none                  |
| Computer lab    | 3 hours         | 15 minutes            |
| Conference room | 4 hours         | 30 minutes            |

### Booking rules

Bookings fall on 15-minute increments between 08:00 and 20:00, last at least 30 minutes,
and cannot start in the past or more than 30 days ahead. A room cannot be double booked
(cleanup time included), a student cannot be in two places at once and holds at most
three upcoming bookings, and attendees must fit the room. The full list is in
[docs/requirements.md](docs/requirements.md).

## Requirements

- JDK 21 or newer
- Maven 3.9 or newer

JavaFX and SQLite are downloaded by Maven. No other installation is needed.

## Build, test and run

```bash
git clone https://github.com/PersianSpock/campus-slot.git
cd campus-slot
mvn test            # run the automated tests
mvn javafx:run      # start the application
```

The database is created automatically on first start, in `data/campusslot.db` inside
the folder you start the application from.

For a first look, open **Settings** and choose **Load demonstration data**.

## Project layout

```
src/main/java/com/campusslot/
    model/        domain objects: Room hierarchy, Student, Booking, TimeSlot
    service/      booking engine, scheduling, analytics, demonstration data
    repository/   repository interfaces; jdbc/ holds the SQLite implementations
    database/     connection, transactions, schema creation
    controller/   JavaFX controllers and dialogs
    exception/    domain-specific exceptions
src/main/resources/   FXML views, CSS, database schema
src/test/java/        unit and integration tests
docs/                 requirements, architecture and diagrams
```

See [docs/architecture.md](docs/architecture.md) for the class diagram, database diagram
and design decisions.

## Tests

`mvn test` runs the JUnit 5 suite: time slot arithmetic, room behaviour, the booking
engine and every booking rule, rescheduling rollback, smart scheduling and ranking,
repositories against a real SQLite database, persistence across restarts, analytics,
CSV export and saved preferences.
