package com.college.cremas.repository;

import com.college.cremas.dto.Views.TeacherOption;
import com.college.cremas.dto.Views.TeacherView;
import com.college.cremas.model.Teacher;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface TeacherRepository extends JpaRepository<Teacher, Long> {

    String MATCH = " FROM Teacher t WHERE t.name LIKE :prefix ESCAPE '!' OR t.username LIKE :prefix ESCAPE '!' OR t.department LIKE :prefix ESCAPE '!'";

    @Query(value = "SELECT new com.college.cremas.dto.Views$TeacherView(t.id, t.name, t.username, t.email, t.department, t.designation)" + MATCH,
        countQuery = "SELECT COUNT(t.id)" + MATCH)
    Page<TeacherView> search(String prefix, Pageable pageable);

    @Query(value = "SELECT new com.college.cremas.dto.Views$TeacherOption(t.id, t.name, t.department)" + MATCH,
        countQuery = "SELECT COUNT(t.id)" + MATCH)
    Page<TeacherOption> searchOptions(String prefix, Pageable pageable);

    /** Reads the teacher and holds its row lock until the transaction ends. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Teacher t WHERE t.id = :id")
    Optional<Teacher> findForBooking(Long id);
}
