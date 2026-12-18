package com.campusslot.exception;

/** Thrown when a booking request breaks a booking rule other than a clash with another booking. */
public class InvalidBookingException extends ValidationException {

    public InvalidBookingException(String message) {
        super(message);
    }
}
