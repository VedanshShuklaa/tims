package com.college.cremas.repository;

import com.college.cremas.model.Schedule;
import com.college.cremas.model.Teacher;
import com.college.cremas.model.Classroom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.util.List;

public interface ScheduleRepository extends JpaRepository<Schedule, Long> {
    
    List<Schedule> findByTeacher(Teacher teacher);
    
    List<Schedule> findByClassroom(Classroom classroom);
    
    @Query("SELECT s FROM Schedule s WHERE s.classroom = :classroom " +
           "AND s.dayOfWeek = :day " +
           "AND ((s.isRecurring = true AND s.isCancelled = false) " +
           "OR (s.isRecurring = false AND s.weekStartDate <= :date AND s.weekEndDate >= :date AND s.isCancelled = false))")
    List<Schedule> findClassroomScheduleForDay(
        @Param("classroom") Classroom classroom,
        @Param("day") Schedule.DayOfWeek day,
        @Param("date") LocalDate date
    );
    
    @Query("SELECT s FROM Schedule s WHERE s.teacher = :teacher " +
           "AND ((s.isRecurring = true AND s.isCancelled = false) " +
           "OR (s.isRecurring = false AND s.weekStartDate <= :endDate AND s.weekEndDate >= :startDate AND s.isCancelled = false))")
    List<Schedule> findTeacherScheduleForWeek(
        @Param("teacher") Teacher teacher,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate
    );
}