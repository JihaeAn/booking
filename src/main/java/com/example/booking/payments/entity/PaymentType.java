package com.example.booking.payments.entity;

/**
 * 결제 수단
 * 주 결제(PRIMARY)와 서브 결제(SUPPLEMENTARY)로 구분한다.
 */
public enum PaymentType {

    POINT(Category.SUPPLEMENTARY),  // 포인트 (내부 자산, DB 차감)
    Y_PAY(Category.PRIMARY),        // Y 페이 (외부 결제)
    PG(Category.PRIMARY);           // PG (외부 결제)

    private final Category category;

    PaymentType(Category category) {
        this.category = category;
    }

    public Category category() {
        return category;
    }

    public boolean isPrimary() {
        return category == Category.PRIMARY;
    }

    public enum Category {
        PRIMARY,        // 주 결제: 카드/Y페이 — 서로 혼용 불가, 최대 1개
        SUPPLEMENTARY   // 서브 결제: 포인트 — 주결제와 함께 또는 단독 사용
    }
}