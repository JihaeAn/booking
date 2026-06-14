package com.example.booking.bookings.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * 예약 요청. payments는 복합결제(POINT + PG 등)를 표현한다.
 */
public record BookingRequest(
        @NotNull Long userId,
        @NotNull Long productId,
        @NotEmpty @Valid List<PaymentLine> payments) {
}