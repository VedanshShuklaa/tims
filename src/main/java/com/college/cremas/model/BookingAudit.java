package com.college.cremas.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** One line per booking change, written in the same transaction as the change itself. */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "booking_audit")
public class BookingAudit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long scheduleId;
    private String action;
    private String actor;
    private String detail;
    private LocalDateTime createdAt = LocalDateTime.now();

    public BookingAudit(Long scheduleId, String action, String actor, String detail) {
        this.scheduleId = scheduleId;
        this.action = action;
        this.actor = actor;
        this.detail = detail;
    }
}
