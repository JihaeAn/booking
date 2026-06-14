package com.example.booking.bookings.dto;

import com.example.booking.bookings.entity.Booking;

/**
 * 예약 응답. 식별자로 멱등성 키를 함께 돌려준다.
 */
public record BookingResponse(String idempotencyKey, String status, int totalAmount) {

    public static BookingResponse from(Booking booking) {
        return new BookingResponse(
                booking.getIdempotencyKey(),
                booking.getStatus().name(),
                booking.getTotalAmount());
    }
}