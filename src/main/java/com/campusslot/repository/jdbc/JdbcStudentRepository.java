package com.campusslot.repository.jdbc;

import com.campusslot.database.DatabaseManager;
import com.campusslot.model.Student;
import com.campusslot.repository.StudentRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public final class JdbcStudentRepository extends JdbcRepository implements StudentRepository {

    private static final String SELECT = "SELECT id, student_no, name, email, active FROM students";

    public JdbcStudentRepository(DatabaseManager database) {
        super(database);
    }

    @Override
    public Student save(Student student) {
        long id = insert("INSERT INTO students (student_no, name, email, active) VALUES (?, ?, ?, ?)",
                student.getStudentNo(), student.getName(), student.getEmail(), student.isActive());
        return new Student(id, student.getStudentNo(), student.getName(), student.getEmail(),
                student.isActive());
    }

    @Override
    public void update(Student student) {
        execute("UPDATE students SET name = ?, email = ?, active = ? WHERE id = ?",
                student.getName(), student.getEmail(), student.isActive(), student.getId());
    }

    @Override
    public Optional<Student> findById(long id) {
        return queryOne(SELECT + " WHERE id = ?", JdbcStudentRepository::map, id);
    }

    @Override
    public List<Student> findAll() {
        return query(SELECT + " ORDER BY name COLLATE NOCASE", JdbcStudentRepository::map);
    }

    @Override
    public Optional<Student> findByStudentNo(String studentNo) {
        return queryOne(SELECT + " WHERE student_no = ?", JdbcStudentRepository::map, studentNo);
    }

    @Override
    public Optional<Student> findByEmail(String email) {
        return queryOne(SELECT + " WHERE email = ?", JdbcStudentRepository::map, email);
    }

    private static Student map(ResultSet row) throws SQLException {
        return new Student(row.getLong("id"), row.getString("student_no"), row.getString("name"),
                row.getString("email"), row.getInt("active") == 1);
    }
}
