package com.example.booking.global.exception;

import org.springframework.http.HttpStatus;

/**
 * 비즈니스 에러 코드. HTTP 상태와 사용자 메시지를 한 곳에서 관리한다.
 */
public enum ErrorCode {

    // 재고 / 선착순
    SOLD_OUT(HttpStatus.CONFLICT, "재고가 모두 소진되었습니다."),
    ALREADY_BOOKED(HttpStatus.CONFLICT, "이미 예약한 상품입니다."),
    DUPLICATE_REQUEST(HttpStatus.CONFLICT, "이미 처리된 요청입니다."),
    PROCESSING(HttpStatus.CONFLICT, "동일 요청이 처리 중입니다. 잠시 후 다시 시도해 주세요."),

    // 상품
    PRODUCT_NOT_FOUND(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다."),
    PRODUCT_NOT_OPEN(HttpStatus.BAD_REQUEST, "예약 가능한 시간이 아닙니다."),

    // 사용자 / 포인트
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다."),
    INSUFFICIENT_POINT(HttpStatus.BAD_REQUEST, "포인트 잔액이 부족합니다."),

    // 결제
    INVALID_PAYMENT_AMOUNT(HttpStatus.BAD_REQUEST, "결제 금액 합계가 상품 가격과 일치하지 않습니다."),
    INVALID_PAYMENT_COMBINATION(HttpStatus.BAD_REQUEST, "허용되지 않는 결제 수단 조합입니다."),
    PAYMENT_FAILED(HttpStatus.BAD_GATEWAY, "결제에 실패했습니다."),

    // 인프라 장애 (fail-closed)
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "일시적으로 예약을 처리할 수 없습니다. 잠시 후 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String message() {
        return message;
    }
}