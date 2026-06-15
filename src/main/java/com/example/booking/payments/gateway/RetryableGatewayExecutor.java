package com.example.booking.payments.gateway;

import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 외부 결제 호출을 재시도 정책으로 감싼다.
 * PG 장애의 대부분은 순간적인 오류(타임아웃 1회 등)이므로, 같은 요청 안에서 짧게 재시도하면 이용자는 외부 장애를 체감하지 못한 채 결제가 완료된다.
 * 단, 재시도가 의미 있는 일시적 실패만 재시도하고, 한도 초과/카드 거절 같은 영구적 실패는 즉시 던져 불필요한 대기를 만들지 않는다.
 */
@Slf4j
@Component
public class RetryableGatewayExecutor {

    private final int maxAttempts;
    private final long backoffMillis;

    public RetryableGatewayExecutor(
            @Value("${booking.payment.retry.max-attempts:3}") int maxAttempts,
            @Value("${booking.payment.retry.backoff-millis:100}") long backoffMillis) {
        this.maxAttempts = maxAttempts;
        this.backoffMillis = backoffMillis;
    }

    /** 반환값이 없는 외부 호출(환불 등)을 같은 재시도 정책으로 감싼다. */
    public void execute(Runnable gatewayCall) {
        execute(() -> {
            gatewayCall.run();
            return null;
        });
    }

    public GatewayResult execute(Supplier<GatewayResult> gatewayCall) {
        int attempt = 0;
        while (true) {
            attempt++;
            try {
                return gatewayCall.get();
            } catch (PaymentGatewayException e) {
                if (!e.isRetryable() || attempt >= maxAttempts) {
                    throw e;
                }
                log.warn("외부 결제 일시 실패, 재시도 {}/{}: {}", attempt, maxAttempts, e.getMessage());
                sleep(backoffMillis * attempt); // 선형 백오프: 100ms, 200ms, ...
            }
        }
    }

    private void sleep(long millis) {
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PaymentGatewayException("결제 재시도 대기 중 중단됨", false);
        }
    }
}
