package com.example.booking.payments.strategy;

import com.example.booking.global.exception.BusinessException;
import com.example.booking.global.exception.ErrorCode;
import com.example.booking.payments.entity.PaymentType;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * 결제 수단별 {@link PaymentStrategy}를 조회한다. 모든 전략 빈을 주입받아 타입별 Map으로 구성하므로,
 * 신규 수단 추가 시 이 클래스도 Booking 로직도 수정할 필요가 없다.
 */
@Component
public class PaymentStrategyResolver {

    private final Map<PaymentType, PaymentStrategy> strategies;

    public PaymentStrategyResolver(List<PaymentStrategy> strategyBeans) {
        this.strategies = strategyBeans.stream()
                .collect(Collectors.toMap(PaymentStrategy::type, Function.identity()));
    }

    public PaymentStrategy get(PaymentType type) {
        PaymentStrategy strategy = strategies.get(type);
        if (strategy == null) {
            throw new BusinessException(ErrorCode.INVALID_PAYMENT_COMBINATION);
        }
        return strategy;
    }
}