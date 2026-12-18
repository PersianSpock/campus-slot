CREATE TABLE IF NOT EXISTS students (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    student_no TEXT    NOT NULL UNIQUE,
    name       TEXT    NOT NULL,
    email      TEXT    NOT NULL UNIQUE COLLATE NOCASE,
    active     INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1))
);

CREATE TABLE IF NOT EXISTS rooms (
    id       INTEGER PRIMARY KEY AUTOINCREMENT,
    name     TEXT    NOT NULL UNIQUE COLLATE NOCASE,
    type     TEXT    NOT NULL CHECK (type IN ('STUDY_ROOM', 'COMPUTER_LAB', 'CONFERENCE_ROOM')),
    building TEXT    NOT NULL,
    capacity INTEGER NOT NULL CHECK (capacity > 0),
    active   INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1))
);

CREATE TABLE IF NOT EXISTS room_equipment (
    room_id   INTEGER NOT NULL REFERENCES rooms (id) ON DELETE CASCADE,
    equipment TEXT    NOT NULL COLLATE NOCASE,
    PRIMARY KEY (room_id, equipment)
);

CREATE TABLE IF NOT EXISTS bookings (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    student_id INTEGER NOT NULL REFERENCES students (id),
    room_id    INTEGER NOT NULL REFERENCES rooms (id),
    start_time TEXT    NOT NULL,
    end_time   TEXT    NOT NULL,
    attendees  INTEGER NOT NULL CHECK (attendees > 0),
    status     TEXT    NOT NULL CHECK (status IN ('CONFIRMED', 'CANCELLED')),
    created_at TEXT    NOT NULL,
    CHECK (end_time > start_time)
);

CREATE INDEX IF NOT EXISTS idx_bookings_room_start ON bookings (room_id, start_time);

CREATE INDEX IF NOT EXISTS idx_bookings_student_start ON bookings (student_id, start_time);

CREATE TABLE IF NOT EXISTS settings (
    key   TEXT PRIMARY KEY,
    value TEXT NOT NULL
);
