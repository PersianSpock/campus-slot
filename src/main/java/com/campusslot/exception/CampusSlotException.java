package com.campusslot.exception;

/** Base type for every failure the application reports to the operator. */
public class CampusSlotException extends RuntimeException {

    public CampusSlotException(String message) {
        super(message);
    }

    public CampusSlotException(String message, Throwable cause) {
        super(message, cause);
    }
}
