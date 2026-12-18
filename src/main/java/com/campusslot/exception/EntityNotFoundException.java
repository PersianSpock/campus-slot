package com.campusslot.exception;

/** Thrown when a record referenced by id does not exist. */
public class EntityNotFoundException extends CampusSlotException {

    public EntityNotFoundException(String entity, long id) {
        super(entity + " with id " + id + " was not found.");
    }
}
