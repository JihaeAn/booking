package com.example.booking.bookings.reservation;

import java.time.Duration;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.springframework.stereotype.Component;

/**
 * Redis 재고 카운터의 시드/조회를 담당한다.
 * (차감은 {@link ReservationService}의 Lua가 수행)
 * 키 규칙은 {@link RedisKeys}로 공통화한다.
 */
@Component
public class StockStore {

    private final RedissonClient redissonClient;

    public StockStore(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    /**
     * 재고를 시드한다. setIfAbsent(SETNX)이므로 이미 시드됐거나 차감이 진행 중인 카운터는
     * 절대 덮어쓰지 않는다 → 스케줄러 중복 실행/앱 재기동에도 멱등하다.
     */
    public void seedIfAbsent(Long productId, int quantity, Duration ttl) {
        var bucket = redissonClient.getBucket(RedisKeys.stock(productId), StringCodec.INSTANCE);
        if (ttl != null && !ttl.isNegative() && !ttl.isZero()) {
            bucket.setIfAbsent(String.valueOf(quantity), ttl);
        } else {
            bucket.setIfAbsent(String.valueOf(quantity));
        }
    }

    /** 현재 잔여 재고 (레디스에 재고를 쌓지 않았다면 null) */
    public Integer getStock(Long productId) {
        Object value = redissonClient.getBucket(RedisKeys.stock(productId), StringCodec.INSTANCE).get();
        return value == null ? null : Integer.valueOf(value.toString());
    }
}