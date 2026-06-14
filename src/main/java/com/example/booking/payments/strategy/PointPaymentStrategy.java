package com.example.booking.payments.strategy;

import com.example.booking.payments.entity.PaymentType;
import com.example.booking.users.service.PointService;
import org.springframework.stereotype.Component;

/**
 * 포인트 결제
 * 외부 게이트웨이가 아니라 DB의 사용자 포인트를 차감한다.
 */
@Component
public class PointPaymentStrategy implements PaymentStrategy {

    private final PointService pointService;

    public PointPaymentStrategy(PointService pointService) {
        this.pointService = pointService;
    }

    @Override
    public PaymentType type() {
        return PaymentType.POINT;
    }

    @Override
    public boolean external() {
        return false;
    }

    @Override
    public PaymentResult pay(Long userId, int amount) {
        pointService.deduct(userId, amount);
        return PaymentResult.internal(PaymentType.POINT, amount);
    }

    @Override
    public void cancel(PaymentResult result) {
        // 포인트 차감은 confirm 트랜잭션에 포함되어 롤백으로 보상된다. 별도 처리 없음
    }
}