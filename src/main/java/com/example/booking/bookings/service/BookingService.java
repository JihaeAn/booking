package com.example.booking.bookings.service;

import com.example.booking.bookings.dto.BookingRequest;
import com.example.booking.bookings.dto.BookingResponse;
import com.example.booking.bookings.dto.PaymentLine;
import com.example.booking.bookings.entity.Booking;
import com.example.booking.bookings.repository.BookingRepository;
import com.example.booking.bookings.reservation.ReservationResult;
import com.example.booking.bookings.reservation.ReservationService;
import com.example.booking.global.exception.BusinessException;
import com.example.booking.global.exception.ErrorCode;
import com.example.booking.payments.entity.PaymentType;
import com.example.booking.payments.gateway.PaymentGatewayException;
import com.example.booking.payments.strategy.PaymentResult;
import com.example.booking.payments.strategy.PaymentStrategy;
import com.example.booking.payments.strategy.PaymentStrategyResolver;
import com.example.booking.payments.validation.PaymentValidator;
import com.example.booking.products.entity.Product;
import com.example.booking.products.service.ProductReader;
import org.redisson.client.RedisException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 예약 임계 경로 오케스트레이션.
 *
 * <pre>
 *   ① 재고 선점(Redis Lua, 원자) ── 실패 시 990건을 여기서 즉시 거절 (DB/결제 미접근)
 *   ② 상품 로드 + 복합결제 규칙 검증   (선점 성공자에 한해)
 *   ③ 외부 결제 승인(PG/Y페이, 트랜잭션 밖)
 *   ④ 단일 트랜잭션 확정(포인트 차감 + Booking/Payment INSERT)
 *   실패 시 보상: 외부결제 환불 + 재고 선점 복구(release.lua). 포인트는 트랜잭션 롤백으로 처리.
 * </pre>
 *
 * <p>선점을 가장 앞에 두어, 품절로 떨어질 대다수 요청이 DB/결제를 건드리지 않고 Redis 엣지에서
 * 빠져나가게 한다(고가용성의 핵심: fast-reject).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BookingService {

    private final ReservationService reservationService;
    private final ProductReader productReader;
    private final PaymentValidator validator;
    private final PaymentStrategyResolver strategyResolver;
    private final BookingCommandService bookingCommandService;
    private final BookingRepository bookingRepository;

    public BookingResponse book(String idempotencyKey, BookingRequest request) {
        Long productId = request.productId();
        Long userId = request.userId();

        // 1. 요청 형태 검증 (상품 불필요) — 선점 '전'에 걸러, 형태 불량 요청이 재고 슬롯을 점유 못 하게
        validator.validateStructure(request.payments());

        // 2. 재고 선점 — 빠른 거절 지점
        ReservationResult reservation;
        try {
            reservation = reservationService.reserve(productId, userId, idempotencyKey);
        } catch (RedisException e) {
            // Redis 장애 → fail-closed: 초과판매보다 미달이 낫다는 도메인 원칙에 따라 즉시 거절한다.
            // (정합성 최우선. 스파이크는 1~5분이라 잠깐 막아도 허용 가능)
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, e);
        }
        if (!reservation.isSuccess()) {
            return handleNonSuccess(reservation, idempotencyKey);
        }

        // 선점 성공 이후로는 어떤 실패든 보상(환불 + 재고 복구)이 필요하다.
        List<PaymentResult> charged = new ArrayList<>();
        try {
            // 3. 상품 로드 + 금액 검증
            Product product = productReader.getOpenProduct(productId);
            validator.validateAmount(request.payments(), product.getPrice());

            // 4. 외부 결제 승인 (트랜잭션 밖, 보상 대상)
            for (PaymentLine line : request.payments()) {
                PaymentStrategy strategy = strategyResolver.get(line.type());
                if (strategy.external()) {
                    charged.add(strategy.pay(userId, line.amount()));
                }
            }
            Map<PaymentType, PaymentResult> externalResults = charged.stream()
                    .collect(Collectors.toMap(PaymentResult::type, Function.identity()));

            // 5. 단일 트랜잭션 확정
            Booking booking = bookingCommandService.confirm(
                    idempotencyKey, userId, productId, product.getPrice(),
                    request.payments(), externalResults);

            return BookingResponse.from(booking);

        } catch (RuntimeException e) {
            compensate(charged, productId, userId, idempotencyKey);
            throw translate(e);
        }
    }

    /** 실패 보상: 승인된 외부 결제 환불 + 재고 선점 복구 (포인트는 트랜잭션 롤백으로 이미 복구됨) */
    private void compensate(List<PaymentResult> charged, Long productId, Long userId,
                            String idempotencyKey) {
        for (PaymentResult result : charged) {
            try {
                strategyResolver.get(result.type()).cancel(result);
            } catch (RuntimeException refundError) {
                log.error("환불 실패 — 수동 재대조 필요: type={}, pgTxId={}, userId={}, idemKey={}",
                        result.type(), result.pgTransactionId(), userId, idempotencyKey, refundError);
            }
        }
        try {
            reservationService.release(productId, userId, idempotencyKey);
        } catch (RuntimeException releaseError) {
            log.error("재고 선점 복구 실패 — 재고 누수 가능: productId={}, userId={}, idemKey={}",
                    productId, userId, idempotencyKey, releaseError);
        }
    }

    private BusinessException translate(RuntimeException e) {
        if (e instanceof BusinessException be) {
            return be;
        }
        if (e instanceof PaymentGatewayException) {
            return new BusinessException(ErrorCode.PAYMENT_FAILED, e);
        }
        // 그 외(DB 오류 등): 보상은 마쳤으므로 결제 실패로 통일해 응답한다.
        return new BusinessException(ErrorCode.PAYMENT_FAILED, e);
    }

    /**
     * 선점 실패 처리. 중복 요청(멱등)은 기존 예약이 있으면 그 결과를 그대로 돌려주고
     * 아직 완료 전이면 처리 중(409)으로 응답한다.
     */
    private BookingResponse handleNonSuccess(ReservationResult reservation, String idempotencyKey) {
        switch (reservation) {
            case SOLD_OUT -> throw new BusinessException(ErrorCode.SOLD_OUT);
            case ALREADY_BOOKED -> throw new BusinessException(ErrorCode.ALREADY_BOOKED);
            case DUPLICATE_REQUEST -> {
                return bookingRepository.findByIdempotencyKey(idempotencyKey)
                        .map(BookingResponse::from)
                        .orElseThrow(() -> new BusinessException(ErrorCode.PROCESSING));
            }
            default -> throw new BusinessException(ErrorCode.SOLD_OUT);
        }
    }
}