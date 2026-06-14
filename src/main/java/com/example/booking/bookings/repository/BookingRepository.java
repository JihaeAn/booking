package com.example.booking.bookings.repository;

import com.example.booking.bookings.entity.Booking;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    /** 멱등성 키로 기존 예약을 조회한다(동일 요청 재시도 응답 재현용). */
    Optional<Booking> findByIdempotencyKey(String idempotencyKey);
}