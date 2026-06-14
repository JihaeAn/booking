package com.example.booking.payments.gateway;

/** 외부 결제 승인 결과 */
public record GatewayResult(
        String transactionId
) {
}