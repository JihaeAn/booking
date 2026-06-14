package com.example.booking.payments.gateway;

/**
 * 외부 결제 승인 실패
 * retryable 여부로 일시적 오류(네트워크)와 영구 실패(한도 초과)를 구분한다.
 */
public class PaymentGatewayException extends RuntimeException {

    private final boolean retryable;

    public PaymentGatewayException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}