package com.example.booking.payments.validation;

import com.example.booking.bookings.dto.PaymentLine;
import com.example.booking.global.exception.BusinessException;
import com.example.booking.global.exception.ErrorCode;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 복합결제 규칙 검증
 *      1) 동일 수단 중복 금지
 *      2) 주결제(PG/Y페이)는 최대 1개
 *      3) 결제 금액 합계 = 상품 가격
 */
@Component
public class PaymentValidator {

    /**
     * 상품 없이 가능한 요청 형태 검증 (재고 선점 전에 호출)
     */
    public void validateStructure(List<PaymentLine> payments) {
        if (payments == null || payments.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_PAYMENT_COMBINATION);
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

    /** 상품 가격이 필요한 금액 검증. 선점 성공자에 한해 호출한다. */
    public void validateAmount(List<PaymentLine> payments, int productPrice) {
        int sum = payments.stream().mapToInt(PaymentLine::amount).sum();
        if (sum != productPrice) {
            throw new BusinessException(ErrorCode.INVALID_PAYMENT_AMOUNT);
        }
    }
}