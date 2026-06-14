package com.example.booking.payments.strategy;

import com.example.booking.payments.entity.PaymentType;

/**
 * 결제 수단별 처리 전략
 * 신규 수단은 이 인터페이스를 상속받고 @Component 붙이면 자동 등록되어 Booking 핵심 로직 수정 없이 확장된다.
 */
public interface PaymentStrategy {

    PaymentType type();

    /** 외부 결제 여부 */
    boolean external();

    PaymentResult pay(Long userId, int amount);

    /** 보상(취소/환불) - 외부 결제만 의미가 있다 */
    void cancel(PaymentResult result);
}