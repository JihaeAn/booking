package com.example.booking.bookings.reservation;

/**
 * Redis 키 네이밍 규칙을 한 곳에서 관리한다.
 */
public final class RedisKeys {

    private RedisKeys() {
    }

    /** 상품 재고 카운터 (reserve.lua가 DECR 한다) */
    public static String stock(Long productId) {
        return "stock:" + productId;
    }

    /** 해당 상품을 이미 선점한 userId 집합 set (1인 1예약 보장) */
    public static String booked(Long productId) {
        return "booked:" + productId;
    }

    /** 멱등성 키 동일 요청 재시도를 동기 경로에서 차단. */
    public static String idem(String idempotencyKey) {
        return "idem:" + idempotencyKey;
    }
}