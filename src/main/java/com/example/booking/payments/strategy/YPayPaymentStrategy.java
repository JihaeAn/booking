package com.example.booking.payments.strategy;

import com.example.booking.payments.entity.PaymentType;
import com.example.booking.payments.gateway.PaymentGateway;
import com.example.booking.payments.gateway.RetryableGatewayExecutor;
import org.springframework.stereotype.Component;

/** Y페이 결제 */
@Component
public class YPayPaymentStrategy extends AbstractExternalPaymentStrategy {

    public YPayPaymentStrategy(PaymentGateway paymentGateway, RetryableGatewayExecutor retryExecutor) {
        super(paymentGateway, retryExecutor);
    }

    @Override
    public PaymentType type() {
        return PaymentType.Y_PAY;
    }
}