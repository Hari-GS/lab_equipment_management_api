package com.labvault.lab_equipment_management_api.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.labvault.lab_equipment_management_api.domain.Booking;
import com.labvault.lab_equipment_management_api.domain.Equipment;
import com.labvault.lab_equipment_management_api.domain.User;
import com.labvault.lab_equipment_management_api.dto.request.CreateBookingRequest;
import com.labvault.lab_equipment_management_api.dto.response.BookingResponse;
import com.labvault.lab_equipment_management_api.exception.BookingConflictException;
import com.labvault.lab_equipment_management_api.exception.ResourceNotFoundException;
import com.labvault.lab_equipment_management_api.mapper.BookingMapper;
import com.labvault.lab_equipment_management_api.repository.BookingRepository;
import com.labvault.lab_equipment_management_api.repository.EquipmentRepository;
import com.labvault.lab_equipment_management_api.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class BookingService {

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final EquipmentRepository equipmentRepository;

    public BookingService(
            BookingRepository bookingRepository,
            UserRepository userRepository,
            EquipmentRepository equipmentRepository) {
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.equipmentRepository = equipmentRepository;
    }

    @Transactional
    public BookingResponse create(CreateBookingRequest request) {
        User user = userRepository.findById(request.userId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User ID " + request.userId() + " is not found"));

        Equipment equipment = equipmentRepository.findById(request.equipmentId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Equipment ID " + request.equipmentId() + " is not found"));

        // Validate booking period
        if (!request.startAt().isBefore(request.endAt())) {
            throw new IllegalArgumentException(
                    "Booking start time must be before end time");
        }

        // Check overlapping bookings
        boolean hasOverlap = bookingRepository
                .existsOverlappingBooking(
                        request.userId(),
                        request.equipmentId(),
                        request.startAt(),
                        request.endAt());

        if (hasOverlap) {
            throw new BookingConflictException(
                    "You already have a booking for this equipment during the requested period");
        }

        Booking booking = new Booking(user, equipment, request.startAt(), request.endAt(), request.requestNote());

        return BookingMapper.toResponse(bookingRepository.save(booking));
    }

    public BookingResponse getById(Long id) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking ID " + id + " is not found"));

        return BookingMapper.toResponse(booking);
    }
}