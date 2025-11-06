package com.college.cremas.service;

import com.college.cremas.model.*;
import com.college.cremas.repository.*;
import com.college.cremas.dto.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ScheduleService {
    
    @Autowired
    private ScheduleRepository scheduleRepository;
    
    @Autowired
    private ClassroomRepository classroomRepository;
    
    @Autowired
    private TeacherRepository teacherRepository;
    
    public Schedule addSchedule(Teacher teacher, ScheduleRequest request) {
        Classroom classroom = classroomRepository.findByRoomNumber(request.getClassroomNumber())
            .orElseThrow(() -> new RuntimeException("Classroom not found"));
        
        Schedule schedule = new Schedule();
        schedule.setTeacher(teacher);
        schedule.setClassroom(classroom);
        schedule.setDayOfWeek(request.getDayOfWeek());
        schedule.setStartTime(LocalTime.parse(request.getStartTime()));
        schedule.setEndTime(LocalTime.parse(request.getEndTime()));
        schedule.setSubject(request.getSubject());
        schedule.setIsRecurring(request.getIsRecurring());
        schedule.setIsCancelled(false);
        
        if (!request.getIsRecurring()) {
            LocalDate weekStart = request.getWeekStartDate();
            schedule.setWeekStartDate(weekStart);
            schedule.setWeekEndDate(weekStart.plusDays(6));
        }
        
        return scheduleRepository.save(schedule);
    }
    
    public void cancelSchedule(Long scheduleId) {
        Schedule schedule = scheduleRepository.findById(scheduleId)
            .orElseThrow(() -> new RuntimeException("Schedule not found"));
        schedule.setIsCancelled(true);
        scheduleRepository.save(schedule);
    }
    
    public List<AvailabilityResponse> getClassroomAvailability(String roomNumber, LocalDate weekStart) {
        Classroom classroom = classroomRepository.findByRoomNumber(roomNumber)
            .orElseThrow(() -> new RuntimeException("Classroom not found"));
        
        List<AvailabilityResponse> availability = new ArrayList<>();
        
        for (Schedule.DayOfWeek day : Schedule.DayOfWeek.values()) {
            LocalDate currentDate = weekStart.plusDays(day.ordinal());
            List<Schedule> schedules = scheduleRepository.findClassroomScheduleForDay(classroom, day, currentDate);
            
            if (schedules.isEmpty()) {
                availability.add(new AvailabilityResponse(day, "09:00", "17:00", true, null, null));
            } else {
                for (Schedule s : schedules) {
                    availability.add(new AvailabilityResponse(
                        day,
                        s.getStartTime().toString(),
                        s.getEndTime().toString(),
                        false,
                        s.getTeacher().getName(),
                        s.getSubject()
                    ));
                }
            }
        }
        
        return availability;
    }
    
    public List<Schedule> getTeacherSchedule(Long teacherId, LocalDate weekStart) {
        Teacher teacher = teacherRepository.findById(teacherId)
            .orElseThrow(() -> new RuntimeException("Teacher not found"));
        
        LocalDate weekEnd = weekStart.plusDays(6);
        return scheduleRepository.findTeacherScheduleForWeek(teacher, weekStart, weekEnd);
    }
    
    public List<Schedule> getClassroomSchedule(String roomNumber) {
        Classroom classroom = classroomRepository.findByRoomNumber(roomNumber)
            .orElseThrow(() -> new RuntimeException("Classroom not found"));
        
        return scheduleRepository.findByClassroom(classroom);
    }
}