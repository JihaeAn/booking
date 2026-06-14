-- 재고 선점 복구 (보상, 원자적)
-- 결제 실패/타임아웃 시 reserve로 깎은 재고를 되돌린다.
-- idem 키가 살아있을 때만 복구 → 중복 롤백(이중 INCR) 방지
--
-- KEYS[1] = stock  키
-- KEYS[2] = booked 키
-- KEYS[3] = idem   키
-- ARGV[1] = userId
--
-- 반환:  1 = 복구함 / 0 = 복구 대상 아님(이미 롤백됐거나 선점 기록 없음)

if redis.call('EXISTS', KEYS[3]) == 0 then
    return 0
end

redis.call('INCR', KEYS[1])
redis.call('SREM', KEYS[2], ARGV[1])
redis.call('DEL', KEYS[3])
return 1