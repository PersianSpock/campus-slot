package com.campusslot.repository;

import java.util.List;
import java.util.Optional;

/** Storage operations shared by every entity. */
public interface CrudRepository<T> {

    /** Stores a new entity and returns it with its generated id. */
    T save(T entity);

    void update(T entity);

    Optional<T> findById(long id);

    List<T> findAll();
}
