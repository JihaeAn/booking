package com.example.booking.payments.strategy;

import com.example.booking.payments.entity.PaymentType;

/**
 * 결제 수단별 처리 결과
 * 외부 결제는 거래 ID를 담고, 포인트는 null
 */
public record PaymentResult(PaymentType type, int amount, String pgTransactionId) {

    public static PaymentResult internal(PaymentType type, int amount) {
        return new PaymentResult(type, amount, null);
    }

    public static PaymentResult external(PaymentType type, int amount, String pgTransactionId) {
        return new PaymentResult(type, amount, pgTransactionId);
    }
}