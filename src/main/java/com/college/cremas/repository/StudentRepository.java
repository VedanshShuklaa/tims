package com.college.cremas.repository;

import com.college.cremas.model.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    Optional<Student> findByBtId(String btId);
    boolean existsByBtId(String btId);
}