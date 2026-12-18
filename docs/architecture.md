# Architecture

CampusSlot is a layered MVC desktop application. Business rules live in the domain model
and services and know nothing about JavaFX; SQL lives only in the JDBC repositories.

```
JavaFX views (FXML + CSS)
        |
   Controllers            user interaction only
        |
   Services               coordinate business operations, own transactions
     |          |
 Domain model   Repository interfaces
                     |
              JDBC implementations   prepared statements, no business logic
                     |
                  SQLite
```

`AppContext` is the composition root. It builds the repositories and passes them to the
service constructors, so every service can be tested against an in-memory database.

## Class diagram

```mermaid
classDiagram
    class Room {
        <<abstract>>
        -Long id
        -String name
        -String building
        -int capacity
        -boolean active
        -SortedSet~String~ equipment
        +type() RoomType*
        +maxBookingDuration() Duration*
        +cleanupDuration() Duration*
        +blockedSlot(TimeSlot) TimeSlot
        +validateBooking(TimeSlot, int)
        +archive()
        +restore()
    }
    class StudyRoom
    class ComputerLab
    class ConferenceRoom
    Room <|-- StudyRoom
    Room <|-- ComputerLab
    Room <|-- ConferenceRoom

    class Student {
        -Long id
        -String studentNo
        -String name
        -String email
        -boolean active
    }
    class TimeSlot {
        <<record, immutable>>
        +LocalDateTime start
        +LocalDateTime end
        +overlaps(TimeSlot) boolean
        +duration() Duration
    }
    class Booking {
        -Long id
        -int attendees
        -BookingStatus status
        -LocalDateTime createdAt
        +cancel()
        +reschedule(TimeSlot)
        +isUpcoming(LocalDateTime) boolean
        +blocksRoomFor(TimeSlot) boolean
        +occupiesStudentDuring(TimeSlot) boolean
    }
    class BookingStatus {
        <<enumeration>>
        CONFIRMED
        CANCELLED
    }
    class RoomType {
        <<enumeration>>
        STUDY_ROOM
        COMPUTER_LAB
        CONFERENCE_ROOM
    }
    Booking *-- TimeSlot
    Booking o-- Student
    Booking o-- Room
    Booking --> BookingStatus
    Room --> RoomType

    class BookingService
    class BookingValidator
    class SchedulingService
    class RoomService
    class StudentService
    class AnalyticsService
    class DemoDataService
    BookingService --> BookingValidator
    SchedulingService --> BookingValidator

    class BookingRepository {
        <<interface>>
    }
    class RoomRepository {
        <<interface>>
    }
    class StudentRepository {
        <<interface>>
    }
    class JdbcBookingRepository
    class JdbcRoomRepository
    class JdbcStudentRepository
    BookingRepository <|.. JdbcBookingRepository
    RoomRepository <|.. JdbcRoomRepository
    StudentRepository <|.. JdbcStudentRepository
    BookingService --> BookingRepository
    RoomService --> RoomRepository
    StudentService --> StudentRepository
```

## Database

```mermaid
erDiagram
    STUDENTS ||--o{ BOOKINGS : makes
    ROOMS ||--o{ BOOKINGS : hosts
    ROOMS ||--o{ ROOM_EQUIPMENT : has

    STUDENTS {
        integer id PK
        text student_no UK
        text name
        text email UK
        integer active
    }
    ROOMS {
        integer id PK
        text name UK
        text type
        text building
        integer capacity
        integer active
    }
    ROOM_EQUIPMENT {
        integer room_id PK, FK
        text equipment PK
    }
    SETTINGS {
        text key PK
        text value
    }
    BOOKINGS {
        integer id PK
        integer student_id FK
        integer room_id FK
        text start_time
        text end_time
        integer attendees
        text status
        text created_at
    }
```

`SETTINGS` holds application preferences such as the theme and is unrelated to the other
tables.

Archiving a room or deactivating a student only clears an `active` flag, so booking
history is never lost. Foreign keys are enforced on every connection.

## Design decisions

| Decision | Reason |
|----------|--------|
| `Room` is abstract with three subclasses | Maximum duration and cleanup time are behaviour that differs by type, so polymorphism replaces `switch` statements. |
| `RoomType` enum creates the subclasses | One place maps a stored type to its class, used by the repository and the service. |
| `TimeSlot` is an immutable record | A value object with a half-open interval makes "adjacent bookings do not overlap" true by construction. |
| Cleanup is a buffer, not part of the booking | It blocks the room but not the student, and does not count toward the maximum duration. |
| `BookingValidator` is shared | The booking engine enforces the rules and the scheduler reuses the same code to find slots that pass, so a suggestion can always be booked. |
| Check and write in one transaction | SQLite cannot express "no overlap" as a constraint, so the service checks and inserts inside one transaction. |
| `Clock` is injected | "No bookings in the past" and "upcoming" become deterministic in tests. |
| One shared connection | A single-operator desktop app needs no pool, and an in-memory test database stays alive. |
| The theme is chosen through `Views` | Dialogs are separate windows that do not inherit stylesheets, so one place decides which stylesheets every window gets. Colours are variables in `app.css`; `dark.css` only overrides them. |
| "Completed" is derived | A confirmed booking whose end time has passed needs no background job to update it. |

## Smart scheduling

When a request clashes with an existing booking, `SchedulingService` considers the
requested room and every other active room of the same type that is large enough. For
each it finds the earliest start, on a 15-minute grid, at or after the requested time
that passes every booking rule, searching the rest of the day and the next day.
Candidates are ranked by waiting time, then excess capacity, then name, and the best
five are returned. Every suggestion is validated by the same `BookingValidator` the
booking engine uses.
