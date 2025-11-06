package com.college.cremas.controller;

import com.college.cremas.model.Schedule;
import com.college.cremas.service.ScheduleService;
import com.college.cremas.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/student")
@CrossOrigin(origins = "*")
public class StudentController {
    
    @Autowired
    private ScheduleService scheduleService;
    
    @Autowired
    private UserService userService;
    
    @GetMapping("/classroom/{roomNumber}/schedule")
    public ResponseEntity<?> getClassroomSchedule(@PathVariable String roomNumber) {
        try {
            List<Schedule> schedules = scheduleService.getClassroomSchedule(roomNumber);
            return ResponseEntity.ok(schedules);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
    
    @GetMapping("/teacher/{teacherId}/schedule")
    public ResponseEntity<?> getTeacherSchedule(
            @PathVariable Long teacherId,
            @RequestParam String weekStart) {
        try {
            LocalDate date = LocalDate.parse(weekStart);
            List<Schedule> schedules = scheduleService.getTeacherSchedule(teacherId, date);
            return ResponseEntity.ok(schedules);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
    
    @GetMapping("/teachers")
    public ResponseEntity<?> getAllTeachers() {
        return ResponseEntity.ok(userService.getAllTeachers());
    }
}