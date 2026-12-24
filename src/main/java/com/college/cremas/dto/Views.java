package com.college.cremas.dto;

import com.college.cremas.model.Schedule;
import com.college.cremas.model.Schedule.DayOfWeek;
import org.springframework.data.domain.Page;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** What clients receive. No view has a password field; the original API returned the BCrypt hash with every user. */
public final class Views {

    private Views() {}

    public record TeacherView(Long id, String name, String username, String email, String department, String designation) {}

    /** The shorter form students see. */
    public record TeacherOption(Long id, String name, String department) {}

    public record StudentView(Long id, String name, String btId, String username, String email, String branch, Integer semester) {}

    public record RoomRef(String roomNumber, String building) {}

    public record ScheduleView(Long id, DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime,
                               LocalDate weekStartDate, LocalDate weekEndDate, Boolean isRecurring, Boolean isCancelled,
                               String subject, TeacherOption teacher, RoomRef classroom) {

        /** Flat constructor used by the JPQL queries, so one joined query fills the whole object. */
        public ScheduleView(Long id, DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime,
                            LocalDate weekStartDate, LocalDate weekEndDate, Boolean isRecurring, Boolean isCancelled,
                            String subject, Long teacherId, String teacherName, String department,
                            String roomNumber, String building) {
            this(id, dayOfWeek, startTime, endTime, weekStartDate, weekEndDate, isRecurring, isCancelled, subject,
                new TeacherOption(teacherId, teacherName, department), new RoomRef(roomNumber, building));
        }

        public static ScheduleView of(Schedule s) {
            return new ScheduleView(s.getId(), s.getDayOfWeek(), s.getStartTime(), s.getEndTime(), s.getWeekStartDate(),
                s.getWeekEndDate(), s.getIsRecurring(), s.getIsCancelled(), s.getSubject(),
                s.getTeacher().getId(), s.getTeacher().getName(), s.getTeacher().getDepartment(),
                s.getClassroom().getRoomNumber(), s.getClassroom().getBuilding());
        }
    }

    public record AvailabilitySlot(DayOfWeek day, String startTime, String endTime, Boolean isAvailable,
                                   String teacherName, String subject) {}

    public record PageResponse<T>(List<T> items, int page, int size, long total) {
        public static <T> PageResponse<T> of(Page<T> p) {
            return new PageResponse<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements());
        }
    }

    public record ImportResult(int imported, List<RowError> errors) {}

    public record RowError(int row, String message) {}
}
