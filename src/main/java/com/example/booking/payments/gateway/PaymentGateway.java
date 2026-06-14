package com.example.booking.payments.gateway;

import com.example.booking.payments.entity.PaymentType;

public interface PaymentGateway {

    /**
     * 결제 승인
     */
    GatewayResult charge(PaymentType type, Long userId, int amount);

    /**
     * 결제 취소(환불)
     */
    void refund(String transactionId);
}