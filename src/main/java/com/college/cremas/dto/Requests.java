package com.college.cremas.dto;

import com.college.cremas.model.Schedule;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalTime;

/** What clients may send. Entities are never bound directly, so a caller cannot set an id or a role. */
public final class Requests {

    private Requests() {}

    public record Login(@NotBlank String username, @NotBlank String password) {}

    public record NewTeacher(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 100) String username,
        @NotBlank @Size(min = 8, max = 72) String password,
        @Email String email,
        @Size(max = 255) String department,
        @Size(max = 255) String designation) {}

    public record NewStudent(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 50) String btId,
        @NotBlank @Size(max = 100) String username,
        @NotBlank @Size(min = 8, max = 72) String password,
        @Email String email,
        @Size(max = 255) String branch,
        @NotNull @Min(1) @Max(12) Integer semester) {}

    public record NewClassroom(
        @NotBlank @Size(max = 50) String roomNumber,
        @Size(max = 255) String building,
        @NotNull @Min(1) Integer capacity,
        @NotBlank @Pattern(regexp = "CLASSROOM|LAB") String type) {}

    public record Booking(
        @NotBlank String classroomNumber,
        @NotNull Schedule.DayOfWeek dayOfWeek,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime,
        @NotBlank @Size(max = 255) String subject,
        @NotNull Boolean isRecurring,
        LocalDate weekStartDate) {

        @AssertTrue(message = "startTime must be before endTime")
        boolean isTimeOrderValid() {
            return startTime == null || endTime == null || startTime.isBefore(endTime);
        }

        @AssertTrue(message = "weekStartDate is required for a one-week booking")
        boolean isWeekGiven() {
            return isRecurring == null || isRecurring || weekStartDate != null;
        }
    }
}
