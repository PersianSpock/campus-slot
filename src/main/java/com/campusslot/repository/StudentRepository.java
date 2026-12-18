package com.campusslot.repository;

import com.campusslot.model.Student;
import java.util.Optional;

public interface StudentRepository extends CrudRepository<Student> {

    Optional<Student> findByStudentNo(String studentNo);

    Optional<Student> findByEmail(String email);
}
