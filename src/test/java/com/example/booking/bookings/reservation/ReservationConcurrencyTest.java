package com.example.booking.bookings.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.redisson.Redisson;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.redisson.config.Config;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.util.ReflectionTestUtils;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * 실제 Redis(Testcontainers)로 Lua 선점의 동시성 보장을 검증한다.
 * Spring 컨텍스트/MySQL 없이 ReservationService만 격리 테스트한다.
 */
@Testcontainers
@DisplayName("재고 선점 동시성 테스트")
class ReservationConcurrencyTest {

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7.2-alpine")).withExposedPorts(6379);

    static RedissonClient redissonClient;
    static ReservationService reservationService;

    static final Long PRODUCT_ID = 1L;

    @BeforeAll
    static void setUpClient() {
        Config config = new Config();
        config.useSingleServer()
                .setAddress("redis://%s:%d".formatted(REDIS.getHost(), REDIS.getMappedPort(6379)));
        redissonClient = Redisson.create(config);

        reservationService = new ReservationService(redissonClient);
        ReflectionTestUtils.setField(reservationService, "reserveScriptResource",
                new ClassPathResource("lua/reserve.lua"));
        ReflectionTestUtils.setField(reservationService, "releaseScriptResource",
                new ClassPathResource("lua/release.lua"));
        ReflectionTestUtils.invokeMethod(reservationService, "loadScripts");
    }

    @AfterAll
    static void tearDown() {
        if (redissonClient != null) {
            redissonClient.shutdown();
        }
    }

    @BeforeEach
    void flush() {
        redissonClient.getKeys().flushall();
    }

    private void seedStock(int stock) {
        RBucket<String> bucket = redissonClient.getBucket(RedisKeys.stock(PRODUCT_ID), StringCodec.INSTANCE);
        bucket.set(String.valueOf(stock));
    }

    @Test
    @DisplayName("재고 10개에 서로 다른 유저 100명이 동시 요청하면 정확히 10건만 성공한다")
    void exactlyStockCountSucceeds() throws InterruptedException {
        int stock = 10;
        int threads = 100;
        seedStock(stock);

        AtomicInteger success = new AtomicInteger();
        AtomicInteger soldOut = new AtomicInteger();
        ConcurrentHashMap<ReservationResult, AtomicInteger> tally = new ConcurrentHashMap<>();

        // 풀 크기 >= 스레드 수여야 모든 작업이 동시에 출발선(start)에 모인다.
        // (풀이 더 작으면 ready 래치에서 데드락)
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            long userId = i + 1;
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    ReservationResult result = reservationService.reserve(
                            PRODUCT_ID, userId, "idem-" + userId);
                    tally.computeIfAbsent(result, k -> new AtomicInteger()).incrementAndGet();
                    if (result.isSuccess()) {
                        success.incrementAndGet();
                    } else if (result == ReservationResult.SOLD_OUT) {
                        soldOut.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }

        ready.await();
        start.countDown();   // 일제히 출발
        done.await();
        pool.shutdownNow();

        // 정확히 재고 수만큼 성공, 나머지는 품절
        assertThat(success.get()).isEqualTo(stock);
        assertThat(soldOut.get()).isEqualTo(threads - stock);

        // 잔여 재고는 0 (초과 판매 없음)
        String remaining = (String) redissonClient
                .getBucket(RedisKeys.stock(PRODUCT_ID), StringCodec.INSTANCE).get();
        assertThat(Integer.parseInt(remaining)).isZero();
    }

    @Test
    @DisplayName("재고 10개에 서로 다른 유저 1000명이 동시 요청하면 정확히 10건만 성공한다")
    void thousandUsersExactlyStockCountSucceeds() throws InterruptedException {
        int stock = 10;
        int threads = 1000;
        seedStock(stock);

        AtomicInteger success = new AtomicInteger();
        AtomicInteger soldOut = new AtomicInteger();
        ConcurrentHashMap<ReservationResult, AtomicInteger> tally = new ConcurrentHashMap<>();

        // 풀 크기 >= 스레드 수여야 모든 작업이 동시에 출발선(start)에 모인다.
        // (풀이 더 작으면 ready 래치에서 데드락)
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            long userId = i + 1;
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    ReservationResult result = reservationService.reserve(
                            PRODUCT_ID, userId, "idem-" + userId);
                    tally.computeIfAbsent(result, k -> new AtomicInteger()).incrementAndGet();
                    if (result.isSuccess()) {
                        success.incrementAndGet();
                    } else if (result == ReservationResult.SOLD_OUT) {
                        soldOut.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }

        ready.await();
        start.countDown();   // 일제히 출발
        done.await();
        pool.shutdownNow();

        // 정확히 재고 수만큼 성공, 나머지는 품절 (초과 판매 없음)
        assertThat(success.get()).isEqualTo(stock);
        assertThat(soldOut.get()).isEqualTo(threads - stock);

        // 잔여 재고는 0
        String remaining = (String) redissonClient
                .getBucket(RedisKeys.stock(PRODUCT_ID), StringCodec.INSTANCE).get();
        assertThat(Integer.parseInt(remaining)).isZero();
    }

    @Test
    @DisplayName("같은 유저가 동시에 여러 번 요청해도 1건만 성공한다 (1인 1예약)")
    void oneBookingPerUser() throws InterruptedException {
        seedStock(100);
        int attempts = 20;
        long userId = 777L;

        AtomicInteger success = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(attempts);

        for (int i = 0; i < attempts; i++) {
            String idemKey = "idem-same-user-" + i;  // 멱등키는 달라도
            pool.submit(() -> {
                try {
                    start.await();
                    if (reservationService.reserve(PRODUCT_ID, userId, idemKey).isSuccess()) {
                        success.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        done.await();
        pool.shutdownNow();

        assertThat(success.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("동일 멱등키로 두 번 요청하면 두 번째는 중복으로 거부된다")
    void duplicateIdempotencyKeyRejected() {
        seedStock(100);

        ReservationResult first = reservationService.reserve(PRODUCT_ID, 1L, "same-key");
        ReservationResult second = reservationService.reserve(PRODUCT_ID, 2L, "same-key");

        assertThat(first).isEqualTo(ReservationResult.SUCCESS);
        assertThat(second).isEqualTo(ReservationResult.DUPLICATE_REQUEST);
    }
}