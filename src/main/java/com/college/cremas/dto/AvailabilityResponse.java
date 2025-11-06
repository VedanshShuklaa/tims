package com.college.cremas.dto;

import lombok.Data;
import lombok.AllArgsConstructor;
import com.college.cremas.model.Schedule.DayOfWeek;

@Data
@AllArgsConstructor
public class AvailabilityResponse {
    private DayOfWeek day;
    private String startTime;
    private String endTime;
    private Boolean isAvailable;
    private String teacherName;
    private String subject;
}