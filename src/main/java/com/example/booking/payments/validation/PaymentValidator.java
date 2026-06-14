package com.example.booking.payments.validation;

import com.example.booking.bookings.dto.PaymentLine;
import com.example.booking.global.exception.BusinessException;
import com.example.booking.global.exception.ErrorCode;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 복합결제 규칙 검증
 *  1) 결제 금액 합계 = 상품 가격
 *  2) 동일 수단 중복 금지
 *  3) 주결제(PG/Y페이)는 최대 1개
 */
@Component
public class PaymentValidator {

    public void validate(List<PaymentLine> payments, int productPrice) {
        // 결제 금액 검증
        int sum = payments.stream().mapToInt(PaymentLine::amount).sum();
        if (sum != productPrice) {
            throw new BusinessException(ErrorCode.INVALID_PAYMENT_AMOUNT);
        }

        // 동일 수단 중복 금지
        long distinctTypes = payments.stream().map(PaymentLine::type).distinct().count();
        if (distinctTypes != payments.size()) {
            throw new BusinessException(ErrorCode.INVALID_PAYMENT_COMBINATION);
        }

        // 주 결제는 최대 1개 검증
        long primaryCount = payments.stream().filter(p -> p.type().isPrimary()).count();
        if (primaryCount > 1) {
            throw new BusinessException(ErrorCode.INVALID_PAYMENT_COMBINATION);
        }
    }
}