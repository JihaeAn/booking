package com.example.booking.payments.gateway;

import com.example.booking.payments.entity.PaymentType;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * PG 연동 Mock
 * 항상 승인 성공한다(거래 ID 발급) 실제 연동 시 이 구현만 교체하면 된다.
 */
@Component
public class MockPaymentGateway implements PaymentGateway {

    @Override
    public GatewayResult charge(PaymentType type, Long userId, int amount) {
        // 실제로는 외부 PG 호출(네트워크 I/O). 여기서는 거래 ID만 발급한다.
        return new GatewayResult(type.name() + "-" + UUID.randomUUID());
    }

    @Override
    public void refund(String transactionId) {
        // 실제로는 외부 PG 환불 호출. Mock은 x
    }
}