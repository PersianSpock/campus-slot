package com.campusslot.exception;

/** Thrown when input breaks a rule that is not specific to bookings. */
public class ValidationException extends CampusSlotException {

    public ValidationException(String message) {
        super(message);
    }
}
