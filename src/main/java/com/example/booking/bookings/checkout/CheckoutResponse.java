package com.example.booking.bookings.checkout;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalTime;

public record CheckoutResponse(
        Long productId,
        String productName,
        int price,
        @JsonFormat(pattern = "HH:mm:ss", timezone = "Asia/Seoul")
        LocalTime checkInAt,
        @JsonFormat(pattern = "HH:mm:ss", timezone = "Asia/Seoul")
        LocalTime checkOutAt,
        int availablePoint,
        Integer remainingStock) {
}