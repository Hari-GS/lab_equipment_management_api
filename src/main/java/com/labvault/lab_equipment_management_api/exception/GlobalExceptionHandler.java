package com.labvault.lab_equipment_management_api.exception;

import java.net.URI;
import java.util.List;

import com.labvault.lab_equipment_management_api.validation.Violation;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

        @ExceptionHandler(ResourceNotFoundException.class)
        public ResponseEntity<ProblemDetail> handleNotFound(
                        ResourceNotFoundException ex) {

                ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                                HttpStatus.NOT_FOUND,
                                ex.getMessage());

                problem.setTitle("Resource not found");

                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                                .body(problem);
        }

        @ExceptionHandler(IllegalArgumentException.class)
        public ResponseEntity<ProblemDetail> handleBadRequest(
                        IllegalArgumentException ex) {

                ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                                HttpStatus.BAD_REQUEST,
                                ex.getMessage());

                problem.setTitle("Invalid request");

                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(problem);
        }

        @ExceptionHandler(MethodArgumentNotValidException.class)
        public ResponseEntity<ProblemDetail> handleValidation(
                        MethodArgumentNotValidException ex) {

                List<Violation> violations = ex.getBindingResult()
                                .getFieldErrors()
                                .stream()
                                .map(error -> new Violation(
                                                error.getField(),
                                                error.getDefaultMessage() != null
                                                                ? error.getDefaultMessage()
                                                                : "Invalid value"))
                                .toList();

                ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                                HttpStatus.BAD_REQUEST,
                                "One or more request fields are invalid.");

                problem.setTitle("Validation failed");
                problem.setType(URI.create("urn:labvault:problem:validation-error"));
                problem.setProperty("violations", violations);

                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(problem);
        }

        @ExceptionHandler(BookingConflictException.class)
        public ResponseEntity<ProblemDetail> handleBadRequest(
                        BookingConflictException ex) {

                ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                                HttpStatus.CONFLICT,
                                ex.getMessage());

                problem.setTitle("Cannot Send Overlapping Request");

                return ResponseEntity.status(HttpStatus.CONFLICT)
                                .body(problem);
        }

        @ExceptionHandler(DuplicateEmailException.class)
        public ResponseEntity<ProblemDetail> handleDuplicateEmail(DuplicateEmailException ex) {
                ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                                HttpStatus.CONFLICT,
                                ex.getMessage());

                problem.setTitle("Email already registered");
                problem.setType(URI.create("urn:labvault:problem:duplicate-email"));

                return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
        }

        @ExceptionHandler(Exception.class)
        public ResponseEntity<ProblemDetail> handleUnexpectedException(
                        Exception ex) {

                // Should log the actual exception internally in a production application.
                // Dont expose stack traces or internal exception details to clients.

                ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                                HttpStatus.INTERNAL_SERVER_ERROR,
                                "An unexpected error occurred. Please try again later.");

                problem.setTitle("Internal server error");

                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                                .body(problem);
        }
}