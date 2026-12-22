package com.labvault.lab_equipment_management_api.mapper;

import com.labvault.lab_equipment_management_api.dto.response.BookingResponse;
import com.labvault.lab_equipment_management_api.domain.Booking;

public class BookingMapper {

    public static BookingResponse toResponse(Booking booking) {
        return new BookingResponse(
                booking.getId(),
                booking.getUser().getId(),
                booking.getEquipment().getId(),
                booking.getStartAt(),
                booking.getEndAt(),
                booking.getStatus(),
                booking.getRequestNote(),
                booking.getCreatedAt());
    }
}