package com.campusslot.repository;

import com.campusslot.model.Room;
import java.util.Optional;

public interface RoomRepository extends CrudRepository<Room> {

    Optional<Room> findByName(String name);
}
