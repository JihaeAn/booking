package com.example.booking.payments.entity;

public enum PaymentStatus {
    PENDING,    // 결제 요청됨
    COMPLETED,  // 결제 완료
    FAILED,     // 결제 실패
    CANCELLED   // 결제 취소(환불)
}