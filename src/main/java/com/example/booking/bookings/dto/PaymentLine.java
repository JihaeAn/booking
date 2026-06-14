package com.example.booking.bookings.dto;

import com.example.booking.payments.entity.PaymentType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** 복합결제의 한 줄: 결제 수단 + 금액. */
public record PaymentLine(
        @NotNull PaymentType type,
        @Positive int amount) {
}