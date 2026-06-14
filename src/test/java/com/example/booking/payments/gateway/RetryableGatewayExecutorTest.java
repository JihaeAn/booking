package com.example.booking.payments.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("외부 결제 재시도 정책")
class RetryableGatewayExecutorTest {

    // 최대 3회 시도, 백오프 1ms(테스트 속도)
    private final RetryableGatewayExecutor executor = new RetryableGatewayExecutor(3, 1);

    @Test
    @DisplayName("일시적 실패가 이어지다 성공하면, 재시도 끝에 성공을 반환한다")
    void retriesTransientFailureThenSucceeds() {
        AtomicInteger calls = new AtomicInteger();

        GatewayResult result = executor.execute(() -> {
            int n = calls.incrementAndGet();
            if (n < 3) {
                throw new PaymentGatewayException("일시적 타임아웃", true);
            }
            return new GatewayResult("tx-ok");
        });

        assertThat(result.transactionId()).isEqualTo("tx-ok");
        assertThat(calls.get()).isEqualTo(3); // 2번 실패 후 3번째 성공
    }

    @Test
    @DisplayName("영구적 실패(한도초과 등)는 재시도하지 않고 즉시 던진다")
    void doesNotRetryNonRetryable() {
        AtomicInteger calls = new AtomicInteger();

        assertThatThrownBy(() -> executor.execute(() -> {
            calls.incrementAndGet();
            throw new PaymentGatewayException("한도 초과", false);
        })).isInstanceOf(PaymentGatewayException.class);

        assertThat(calls.get()).isEqualTo(1); // 재시도 없음
    }

    @Test
    @DisplayName("일시적 실패가 최대 횟수까지 지속되면 결국 실패를 던진다")
    void givesUpAfterMaxAttempts() {
        AtomicInteger calls = new AtomicInteger();

        assertThatThrownBy(() -> executor.execute(() -> {
            calls.incrementAndGet();
            throw new PaymentGatewayException("PG 다운", true);
        })).isInstanceOf(PaymentGatewayException.class);

        assertThat(calls.get()).isEqualTo(3); // 최대 시도 횟수만큼만
    }
}