package com.example.booking.payments.strategy;

import com.example.booking.payments.entity.PaymentType;
import com.example.booking.payments.gateway.PaymentGateway;
import com.example.booking.payments.gateway.RetryableGatewayExecutor;
import org.springframework.stereotype.Component;

/** PG 결제 */
@Component
public class PgPaymentStrategy extends AbstractExternalPaymentStrategy {

    public PgPaymentStrategy(PaymentGateway paymentGateway, RetryableGatewayExecutor retryExecutor) {
        super(paymentGateway, retryExecutor);
    }

    @Override
    public PaymentType type() {
        return PaymentType.PG;
    }
}