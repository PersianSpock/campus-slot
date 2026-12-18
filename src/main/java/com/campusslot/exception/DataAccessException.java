package com.campusslot.exception;

/** Wraps a low-level persistence failure so that callers never handle SQL exceptions. */
public class DataAccessException extends CampusSlotException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
