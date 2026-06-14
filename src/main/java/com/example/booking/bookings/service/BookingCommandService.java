package com.example.booking.bookings.service;

import com.example.booking.bookings.dto.PaymentLine;
import com.example.booking.bookings.entity.Booking;
import com.example.booking.bookings.entity.BookingStatus;
import com.example.booking.bookings.repository.BookingRepository;
import com.example.booking.payments.entity.Payment;
import com.example.booking.payments.entity.PaymentStatus;
import com.example.booking.payments.entity.PaymentType;
import com.example.booking.payments.repository.PaymentRepository;
import com.example.booking.payments.strategy.PaymentResult;
import com.example.booking.payments.strategy.PaymentStrategy;
import com.example.booking.payments.strategy.PaymentStrategyResolver;
import com.example.booking.products.entity.Product;
import com.example.booking.products.repository.ProductRepository;
import com.example.booking.users.entity.User;
import com.example.booking.users.repository.UserRepository;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 예약 확정을 단일 트랜잭션으로 영속화한다: <b>포인트 차감 + Booking INSERT + Payment INSERT</b>.
 *
 * <p>포인트(내부 자산)는 이 트랜잭션 안에서 차감되므로, 뒤 INSERT가 실패하면 함께 롤백된다
 * ("돈은 빠졌는데 예약이 없는" 상태가 원천 차단). 외부 결제(PG/Y페이)는 네트워크 I/O라
 * 트랜잭션 밖에서 이미 승인되었고, 그 거래 ID만 여기서 함께 기록한다.
 */
@Service
@RequiredArgsConstructor
public class BookingCommandService {

    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final PaymentStrategyResolver strategyResolver;

    @Transactional
    public Booking confirm(String idempotencyKey, Long userId, Long productId, int totalAmount,
                           List<PaymentLine> payments, Map<PaymentType, PaymentResult> externalResults) {

        User user = userRepository.getReferenceById(userId);
        Product product = productRepository.getReferenceById(productId);

        Booking booking = bookingRepository.save(Booking.builder()
                .idempotencyKey(idempotencyKey)
                .user(user)
                .product(product)
                .status(BookingStatus.CONFIRMED)
                .totalAmount(totalAmount)
                .build());

        for (PaymentLine line : payments) {
            PaymentStrategy strategy = strategyResolver.get(line.type());
            String pgTransactionId = null;
            if (strategy.external()) {
                // 트랜잭션 밖에서 이미 승인된 외부 결제 — 거래 ID만 기록
                pgTransactionId = externalResults.get(line.type()).pgTransactionId();
            } else {
                // 내부 자산(포인트) 차감 — 이 트랜잭션에 포함되어 원자적으로 처리
                strategy.pay(userId, line.amount());
            }
            paymentRepository.save(Payment.builder()
                    .booking(booking)
                    .paymentType(line.type())
                    .amount(line.amount())
                    .status(PaymentStatus.COMPLETED)
                    .pgTransactionId(pgTransactionId)
                    .build());
        }

        return booking;
    }
}