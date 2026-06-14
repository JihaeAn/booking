package com.example.booking.bookings.reservation;

/**
 * reserve.lua의 반환 코드를 의미 있는 결과 타입으로 매핑한다.
 */
public enum ReservationResult {

    SUCCESS,            //  1: 선점 성공
    DUPLICATE_REQUEST,  // -1: 동일 멱등성 키 재요청
    ALREADY_BOOKED,     // -2: 이미 이 상품을 예약한 유저 (1인 1예약)
    SOLD_OUT;           // -3: 재고 소진(또는 아직 시드되지 않음)

    public boolean isSuccess() {
        return this == SUCCESS;
    }

    static ReservationResult from(Long code) {
        if (code == null) {
            return SOLD_OUT;
        }
        return switch (code.intValue()) {
            case 1 -> SUCCESS;
            case -1 -> DUPLICATE_REQUEST;
            case -2 -> ALREADY_BOOKED;
            default -> SOLD_OUT; // -3
        };
    }
}