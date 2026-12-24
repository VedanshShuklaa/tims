package com.college.cremas.repository;

import com.college.cremas.model.BookingAudit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingAuditRepository extends JpaRepository<BookingAudit, Long> {
}
