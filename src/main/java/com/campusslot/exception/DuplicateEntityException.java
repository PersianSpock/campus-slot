package com.campusslot.exception;

/** Thrown when a unique value, such as a student number, is already taken. */
public class DuplicateEntityException extends ValidationException {

    public DuplicateEntityException(String message) {
        super(message);
    }
}
