package com.college.cremas.dto;

import lombok.Data;
import com.college.cremas.model.Schedule.DayOfWeek;
import java.time.LocalDate;

@Data
public class ScheduleRequest {
    private String classroomNumber;
    private DayOfWeek dayOfWeek;
    private String startTime; // "14:00"
    private String endTime;   // "15:00"
    private String subject;
    private Boolean isRecurring;
    private LocalDate weekStartDate;
}