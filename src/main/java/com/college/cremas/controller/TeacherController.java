package com.college.cremas.controller;

import com.college.cremas.dto.*;
import com.college.cremas.model.*;
import com.college.cremas.service.ScheduleService;
import com.college.cremas.repository.TeacherRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
@RequestMapping("/api/teacher")
@CrossOrigin(origins = "*")
public class TeacherController {
    
    private static final Logger logger = LoggerFactory.getLogger(TeacherController.class);
    
    @Autowired
    private ScheduleService scheduleService;
    
    @Autowired
    private TeacherRepository teacherRepository;
    
    @PostMapping("/{teacherId}/schedule")
    public ResponseEntity<?> addSchedule(@PathVariable Long teacherId, @RequestBody ScheduleRequest request) {
        try {
            logger.info("Adding schedule for teacher ID: {}", teacherId);
            Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new RuntimeException("Teacher not found"));
            Schedule schedule = scheduleService.addSchedule(teacher, request);
            logger.info("Schedule added successfully with ID: {}", schedule.getId());
            return ResponseEntity.ok(schedule);
        } catch (Exception e) {
            logger.error("Error adding schedule: ", e);
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
    
    @PutMapping("/schedule/{scheduleId}/cancel")
    public ResponseEntity<?> cancelSchedule(@PathVariable Long scheduleId) {
        try {
            scheduleService.cancelSchedule(scheduleId);
            return ResponseEntity.ok(Map.of("message", "Schedule cancelled successfully"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
    
    @GetMapping("/classroom/{roomNumber}/availability")
    public ResponseEntity<?> getClassroomAvailability(
            @PathVariable String roomNumber,
            @RequestParam String weekStart) {
        try {
            LocalDate date = LocalDate.parse(weekStart);
            List<AvailabilityResponse> availability = scheduleService.getClassroomAvailability(roomNumber, date);
            return ResponseEntity.ok(availability);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
    
    @GetMapping("/{teacherId}/schedule")
    public ResponseEntity<?> getMySchedule(@PathVariable Long teacherId, @RequestParam String weekStart) {
        try {
            LocalDate date = LocalDate.parse(weekStart);
            List<Schedule> schedules = scheduleService.getTeacherSchedule(teacherId, date);
            return ResponseEntity.ok(schedules);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
}