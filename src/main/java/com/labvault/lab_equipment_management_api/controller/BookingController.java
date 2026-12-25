package com.labvault.lab_equipment_management_api.controller;

import java.net.URI;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.labvault.lab_equipment_management_api.dto.request.CreateBookingRequest;
import com.labvault.lab_equipment_management_api.dto.response.BookingResponse;
import com.labvault.lab_equipment_management_api.service.BookingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    public ResponseEntity<BookingResponse> create(
            @Valid @RequestBody CreateBookingRequest request) {
        BookingResponse response = bookingService.create(request);
        return ResponseEntity.created(
                URI.create("/api/v1/bookings/" + response.id())).body(response);
    }

    @GetMapping("/me")
    public Page<BookingResponse> getMine(
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        return bookingService.getMine(pageable);
    }

    @GetMapping("/{id}")
    public BookingResponse getById(@PathVariable Long id) {
        return bookingService.getById(id);
    }

    @PostMapping("/{id}/cancel")
    public BookingResponse cancel(@PathVariable Long id) {
        return bookingService.cancel(id);
    }

    @PostMapping("/{id}/approve")
    public BookingResponse approve(@PathVariable Long id) {
        return bookingService.approve(id);
    }

    @PostMapping("/{id}/reject")
    public BookingResponse reject(@PathVariable Long id) {
        return bookingService.reject(id);
    }
}