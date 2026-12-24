package com.college.cremas.repository;

import com.college.cremas.model.Classroom;
import com.college.cremas.model.Schedule.DayOfWeek;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

public interface ClassroomRepository extends JpaRepository<Classroom, Long> {

    boolean existsByRoomNumber(String roomNumber);

    @Query("SELECT c FROM Classroom c WHERE c.roomNumber LIKE :prefix ESCAPE '!' OR c.building LIKE :prefix ESCAPE '!'")
    Page<Classroom> search(String prefix, Pageable pageable);

    /** Reads the room and holds its row lock until the transaction ends. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Classroom c WHERE c.roomNumber = :roomNumber")
    Optional<Classroom> findForBooking(String roomNumber);

    @Query("""
        SELECT c FROM Classroom c WHERE c.capacity >= :minCapacity AND NOT EXISTS (
          SELECT s.id FROM Schedule s WHERE s.classroom = c AND s.isCancelled = false
            AND (s.occursOn IS NULL OR s.occursOn = :date)
            AND s.dayOfWeek = :day AND s.startTime < :end AND s.endTime > :start)""")
    Page<Classroom> findFree(LocalDate date, DayOfWeek day, LocalTime start, LocalTime end, int minCapacity, Pageable pageable);
}
