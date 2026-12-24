package com.college.cremas.controller;

import com.college.cremas.dto.Views.PageResponse;
import com.college.cremas.dto.Views.ScheduleView;
import com.college.cremas.dto.Views.TeacherOption;
import com.college.cremas.repository.TeacherRepository;
import com.college.cremas.service.ScheduleService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/student")
public class StudentController {

    private final ScheduleService schedules;
    private final TeacherRepository teachers;

    public StudentController(ScheduleService schedules, TeacherRepository teachers) {
        this.schedules = schedules;
        this.teachers = teachers;
    }

    @GetMapping("/classroom/{roomNumber}/schedule")
    public List<ScheduleView> classroomSchedule(@PathVariable String roomNumber) {
        return schedules.roomSchedule(roomNumber);
    }

    @GetMapping("/teacher/{teacherId}/schedule")
    public List<ScheduleView> teacherSchedule(@PathVariable Long teacherId, @RequestParam LocalDate weekStart) {
        return schedules.teacherWeek(teacherId, weekStart);
    }

    @GetMapping("/teachers")
    public PageResponse<TeacherOption> teachers(@RequestParam(defaultValue = "") String q,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(teachers.searchOptions(Lists.prefix(q), Lists.page(page, size)));
    }
}
