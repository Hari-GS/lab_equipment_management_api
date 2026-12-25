package com.labvault.lab_equipment_management_api.service;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.labvault.lab_equipment_management_api.domain.Booking;
import com.labvault.lab_equipment_management_api.domain.BookingStatus;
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
import com.labvault.lab_equipment_management_api.security.SecurityUtils;

@Service
@Transactional(readOnly = true)
public class BookingService {

        private static final List<BookingStatus> BLOCKING_STATUSES = List.of(BookingStatus.PENDING,
                        BookingStatus.APPROVED);

        private final BookingRepository bookingRepository;
        private final EquipmentRepository equipmentRepository;
        private final UserRepository userRepository;
        private final SecurityUtils securityUtils;

        public BookingService(
                        BookingRepository bookingRepository,
                        EquipmentRepository equipmentRepository,
                        UserRepository userRepository,
                        SecurityUtils securityUtils) {
                this.bookingRepository = bookingRepository;
                this.equipmentRepository = equipmentRepository;
                this.userRepository = userRepository;
                this.securityUtils = securityUtils;
        }

        @Transactional
        @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
        public BookingResponse create(CreateBookingRequest request) {
                Long currentUserId = securityUtils.currentUserId();

                User user = userRepository.findById(currentUserId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "User ID " + currentUserId + " is not found"));

                Equipment equipment = equipmentRepository.findById(request.equipmentId())
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Equipment ID " + request.equipmentId() + " is not found"));

                if (!request.startAt().isBefore(request.endAt())) {
                        throw new IllegalArgumentException("Booking start time must be before end time.");
                }

                boolean overlapping = bookingRepository.existsOverlappingBooking(
                                currentUserId,
                                request.equipmentId(),
                                BLOCKING_STATUSES,
                                request.startAt(),
                                request.endAt());

                if (overlapping) {
                        throw new BookingConflictException(
                                        "You already have a booking for this equipment during the requested period.");
                }

                Booking booking = new Booking(
                                user,
                                equipment,
                                request.startAt(),
                                request.endAt(),
                                request.requestNote());

                return BookingMapper.toResponse(bookingRepository.save(booking));
        }

        public Page<BookingResponse> getMine(Pageable pageable) {
                Long currentUserId = securityUtils.currentUserId();

                return bookingRepository.findByUserId(currentUserId, pageable)
                                .map(BookingMapper::toResponse);
        }

        public BookingResponse getById(Long id) {
                Booking booking = findVisibleBooking(id);
                return BookingMapper.toResponse(booking);
        }

        @Transactional
        public BookingResponse cancel(Long id) {
                Long currentUserId = securityUtils.currentUserId();
                Booking booking = bookingRepository.findById(id)
                                .orElseThrow(() -> bookingNotFound(id));

                if (!booking.getUser().getId().equals(currentUserId)) {
                        throw bookingNotFound(id);
                }

                booking.cancelByOwner(currentUserId);
                return BookingMapper.toResponse(booking);
        }

        @Transactional
        @PreAuthorize("hasRole('ADMIN')")
        public BookingResponse approve(Long id) {
                Booking booking = bookingRepository.findById(id)
                                .orElseThrow(() -> bookingNotFound(id));

                User reviewer = currentUser();
                booking.approveBy(reviewer);

                return BookingMapper.toResponse(booking);
        }

        @Transactional
        @PreAuthorize("hasRole('ADMIN')")
        public BookingResponse reject(Long id) {
                Booking booking = bookingRepository.findById(id)
                                .orElseThrow(() -> bookingNotFound(id));

                User reviewer = currentUser();
                booking.rejectBy(reviewer);

                return BookingMapper.toResponse(booking);
        }

        private Booking findVisibleBooking(Long id) {
                Booking booking = bookingRepository.findById(id)
                                .orElseThrow(() -> bookingNotFound(id));

                boolean admin = org.springframework.security.core.context.SecurityContextHolder
                                .getContext().getAuthentication().getAuthorities().stream()
                                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));

                if (!admin && !booking.getUser().getId().equals(securityUtils.currentUserId())) {
                        throw bookingNotFound(id);
                }

                return booking;
        }

        private User currentUser() {
                Long userId = securityUtils.currentUserId();

                return userRepository.findById(userId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "User ID " + userId + " is not found"));
        }

        private ResourceNotFoundException bookingNotFound(Long id) {
                return new ResourceNotFoundException("Booking ID " + id + " is not found");
        }
}
