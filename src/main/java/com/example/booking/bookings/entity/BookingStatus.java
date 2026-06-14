package com.example.booking.bookings.entity;

public enum BookingStatus {
    PENDING,    // 재고 선점 후 결제 대기
    CONFIRMED,  // 결제 완료
    CANCELLED,  // 사용자/시스템 취소
    FAILED      // 결제 실패 등으로 확정 실패
}