package com.college.cremas.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.stream.Collectors;

/** One place that turns failures into {"message": "..."} with a meaningful status code. */
@RestControllerAdvice
public class ApiErrors {

    private static final Logger logger = LoggerFactory.getLogger(ApiErrors.class);

    @ExceptionHandler
    ResponseEntity<?> status(ResponseStatusException e) {
        return body(HttpStatus.valueOf(e.getStatusCode().value()), e.getReason());
    }

    @ExceptionHandler
    ResponseEntity<?> invalid(MethodArgumentNotValidException e) {
        return body(HttpStatus.BAD_REQUEST, e.getBindingResult().getFieldErrors().stream()
            .map(f -> f.getField().equals("timeOrderValid") || f.getField().equals("weekGiven")
                ? f.getDefaultMessage() : f.getField() + " " + f.getDefaultMessage())
            .sorted().collect(Collectors.joining(", ")));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<?> unreadable(Exception e) {
        return body(HttpStatus.BAD_REQUEST, "Request has a missing or badly formatted value");
    }

    @ExceptionHandler
    ResponseEntity<?> constraint(DataIntegrityViolationException e) {
        logger.info("Rejected by a database constraint: {}", e.getMostSpecificCause().getMessage());
        return body(HttpStatus.CONFLICT, "Already exists, or is still used by other records");
    }

    private static ResponseEntity<?> body(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("message", message == null ? status.getReasonPhrase() : message));
    }
}
