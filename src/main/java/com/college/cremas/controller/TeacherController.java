package com.college.cremas.controller;

import com.college.cremas.config.JwtService.AuthUser;
import com.college.cremas.dto.Requests.Booking;
import com.college.cremas.dto.Views.AvailabilitySlot;
import com.college.cremas.dto.Views.PageResponse;
import com.college.cremas.dto.Views.ScheduleView;
import com.college.cremas.model.Classroom;
import com.college.cremas.service.ScheduleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/teacher")
public class TeacherController {

    private final ScheduleService schedules;

    public TeacherController(ScheduleService schedules) {
        this.schedules = schedules;
    }

    @PostMapping("/{teacherId}/schedule")
    public ScheduleView book(@PathVariable long teacherId, @AuthenticationPrincipal AuthUser me, @Valid @RequestBody Booking request) {
        requireSelf(teacherId, me);
        return schedules.book(me, request);
    }

    @PutMapping("/schedule/{scheduleId}/cancel")
    public Map<String, String> cancel(@PathVariable Long scheduleId, @AuthenticationPrincipal AuthUser me) {
        schedules.cancel(me, scheduleId);
        return Map.of("message", "Schedule cancelled successfully");
    }

    @GetMapping("/{teacherId}/schedule")
    public List<ScheduleView> mySchedule(@PathVariable long teacherId, @AuthenticationPrincipal AuthUser me, @RequestParam LocalDate weekStart) {
        requireSelf(teacherId, me);
        return schedules.teacherWeek(teacherId, weekStart);
    }

    @GetMapping("/classroom/{roomNumber}/availability")
    public List<AvailabilitySlot> availability(@PathVariable String roomNumber, @RequestParam LocalDate weekStart) {
        return schedules.availability(roomNumber, weekStart);
    }

    @GetMapping("/free-rooms")
    public PageResponse<Classroom> freeRooms(@RequestParam LocalDate date, @RequestParam LocalTime start, @RequestParam LocalTime end,
                                             @RequestParam(defaultValue = "0") int minCapacity,
                                             @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(schedules.freeRooms(date, start, end, minCapacity, Lists.page(page, size)));
    }

    private static void requireSelf(long teacherId, AuthUser me) {
        if (teacherId != me.id()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only use your own schedule");
    }
}
