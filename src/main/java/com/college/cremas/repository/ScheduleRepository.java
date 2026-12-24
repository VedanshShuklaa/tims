package com.college.cremas.repository;

import com.college.cremas.dto.Views.ScheduleView;
import com.college.cremas.model.Schedule;
import com.college.cremas.model.Schedule.DayOfWeek;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface ScheduleRepository extends JpaRepository<Schedule, Long> {

    /** One joined query that returns finished response objects, instead of one extra query per teacher. */
    String VIEW = """
        SELECT new com.college.cremas.dto.Views$ScheduleView(s.id, s.dayOfWeek, s.startTime, s.endTime,
            s.weekStartDate, s.weekEndDate, s.isRecurring, s.isCancelled, s.subject,
            t.id, t.name, t.department, c.roomNumber, c.building)
        FROM Schedule s JOIN s.teacher t JOIN s.classroom c
        WHERE s.isCancelled = false AND\s""";

    String IN_RANGE = " AND (s.occursOn IS NULL OR s.occursOn BETWEEN :from AND :to)";
    String OVERLAPS = " AND s.isCancelled = false AND s.dayOfWeek = :day AND s.startTime < :end AND s.endTime > :start" + IN_RANGE;

    @Query(VIEW + "c.roomNumber = :roomNumber")
    List<ScheduleView> findForRoom(String roomNumber);

    @Query(VIEW + "c.roomNumber = :roomNumber" + IN_RANGE)
    List<ScheduleView> findForRoom(String roomNumber, LocalDate from, LocalDate to);

    @Query(VIEW + "t.id = :teacherId" + IN_RANGE)
    List<ScheduleView> findForTeacher(Long teacherId, LocalDate from, LocalDate to);

    @Query("SELECT COUNT(s.id) FROM Schedule s WHERE s.classroom.id = :classroomId" + OVERLAPS)
    long countRoomConflicts(Long classroomId, DayOfWeek day, LocalTime start, LocalTime end, LocalDate from, LocalDate to);

    @Query("SELECT COUNT(s.id) FROM Schedule s WHERE s.teacher.id = :teacherId" + OVERLAPS)
    long countTeacherConflicts(Long teacherId, DayOfWeek day, LocalTime start, LocalTime end, LocalDate from, LocalDate to);
}
