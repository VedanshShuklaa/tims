package com.college.cremas.repository;

import com.college.cremas.dto.Views.StudentView;
import com.college.cremas.model.Student;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface StudentRepository extends JpaRepository<Student, Long> {

    String VIEW = "SELECT new com.college.cremas.dto.Views$StudentView(s.id, s.name, s.btId, s.username, s.email, s.branch, s.semester) FROM Student s ";
    String MATCH = "WHERE s.name LIKE :prefix ESCAPE '!' OR s.btId LIKE :prefix ESCAPE '!' OR s.username LIKE :prefix ESCAPE '!'";

    @Query(value = VIEW, countQuery = "SELECT COUNT(s.id) FROM Student s")
    Page<StudentView> findPage(Pageable pageable);

    @Query(value = VIEW + MATCH, countQuery = "SELECT COUNT(s.id) FROM Student s " + MATCH)
    Page<StudentView> search(String prefix, Pageable pageable);
}
