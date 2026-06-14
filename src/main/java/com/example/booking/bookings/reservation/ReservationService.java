package com.example.booking.bookings.reservation;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.redisson.api.RScript;
import org.redisson.api.RedissonClient;
import org.redisson.client.RedisException;
import org.redisson.client.codec.StringCodec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

/**
 * 재고 선점/복구를 Redis Lua 스크립트로 원자 처리한다.
 * 스크립트는 부팅 시 SHA를 캐싱한다.
 */
@Service
public class ReservationService {

    private static final long IDEM_TTL_SECONDS = 3600L; // 멱등성 키 보존 1시간

    private final RedissonClient redissonClient;

    @Value("classpath:lua/reserve.lua")
    private Resource reserveScriptResource;

    @Value("classpath:lua/release.lua")
    private Resource releaseScriptResource;

    private String reserveScript;
    private String releaseScript;
    private String reserveSha;
    private String releaseSha;

    public ReservationService(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    @PostConstruct
    private void loadScripts() {
        this.reserveScript = read(reserveScriptResource);
        this.releaseScript = read(releaseScriptResource);
        RScript script = redissonClient.getScript(StringCodec.INSTANCE);
        this.reserveSha = script.scriptLoad(reserveScript);
        this.releaseSha = script.scriptLoad(releaseScript);
    }

    /**
     * 재고를 선점한다. 멱등 & 1인 1예약 & 재고 검사를 원자적으로 수행한다.
     */
    public ReservationResult reserve(Long productId, Long userId, String idempotencyKey) {
        Long code = evalReserve(productId, userId, idempotencyKey);
        return ReservationResult.from(code);
    }

    private Long evalReserve(Long productId, Long userId, String idempotencyKey) {
        List<Object> keys = keysOf(productId, idempotencyKey);
        try {
            return eval(reserveSha, keys, String.valueOf(userId), String.valueOf(IDEM_TTL_SECONDS));
        } catch (RedisException e) {
            // Redis 캐시가 비워졌다면 저장 후 재시도
            this.reserveSha = redissonClient.getScript(StringCodec.INSTANCE).scriptLoad(reserveScript);
            return eval(reserveSha, keys, String.valueOf(userId), String.valueOf(IDEM_TTL_SECONDS));
        }
    }

    /**
     * 선점한 재고를 복구한다(보상). 멱등성 키가 살아있을 때만 복구해 이중 롤백을 막는다.
     *
     * @return 실제 복구가 일어났으면 true
     */
    public boolean release(Long productId, Long userId, String idempotencyKey) {
        List<Object> keys = keysOf(productId, idempotencyKey);
        Long res;
        try {
            res = eval(releaseSha, keys, String.valueOf(userId));
        } catch (RedisException e) {
            // Redis 캐시가 비워졌다면 저장 후 재시도
            this.releaseSha = redissonClient.getScript(StringCodec.INSTANCE).scriptLoad(releaseScript);
            res = eval(releaseSha, keys, String.valueOf(userId));
        }
        return res != null && res == 1L;
    }

    /** EVALSHA 실행. NOSCRIPT(스크립트 캐시 유실)는 호출부에서 재적재 후 재시도한다. */
    private Long eval(String sha, List<Object> keys, Object... argv) {
        return redissonClient.getScript(StringCodec.INSTANCE)
                .evalSha(RScript.Mode.READ_WRITE, sha, RScript.ReturnType.INTEGER, keys, argv);
    }

    private List<Object> keysOf(Long productId, String idempotencyKey) {
        return List.of(
                RedisKeys.stock(productId),
                RedisKeys.booked(productId),
                RedisKeys.idem(idempotencyKey));
    }

    private String read(Resource resource) {
        try {
            return StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Lua 스크립트 로드 실패: " + resource, e);
        }
    }
}