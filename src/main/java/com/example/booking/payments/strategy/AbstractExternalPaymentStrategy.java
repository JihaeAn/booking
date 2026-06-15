package com.example.booking.payments.strategy;

import com.example.booking.payments.gateway.GatewayResult;
import com.example.booking.payments.gateway.PaymentGateway;
import com.example.booking.payments.gateway.RetryableGatewayExecutor;

/**
 * 외부 게이트웨이 경유 결제(PG/Y페이)의 공통 구현
 */
public abstract class AbstractExternalPaymentStrategy implements PaymentStrategy {

    protected final PaymentGateway paymentGateway;
    protected final RetryableGatewayExecutor retryExecutor;

    protected AbstractExternalPaymentStrategy(PaymentGateway paymentGateway,
                                              RetryableGatewayExecutor retryExecutor) {
        this.paymentGateway = paymentGateway;
        this.retryExecutor = retryExecutor;
    }

    @Override
    public boolean external() {
        return true;
    }

    @Override
    public PaymentResult pay(Long userId, int amount) {
        GatewayResult result = retryExecutor.execute(() -> paymentGateway.charge(type(), userId, amount));
        return PaymentResult.external(type(), amount, result.transactionId());
    }

    @Override
    public void cancel(PaymentResult result) {
        if (result.pgTransactionId() != null) {
            // 환불도 승인과 같은 재시도 정책으로 감싼다
            retryExecutor.execute(() -> paymentGateway.refund(result.pgTransactionId()));
        }
    }
}