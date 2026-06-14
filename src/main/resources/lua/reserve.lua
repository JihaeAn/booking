-- 재고 선점 (원자적)
-- Redis는 싱글 스레드 → 이 스크립트 전체가 하나의 임계구역으로 실행된다.
-- 멱등성 검사 → 1인 1예약 검사 → 재고 검사 → (통과 시에만) 차감/기록을 한 번에 처리
--
-- KEYS[1] = stock  키 (string 카운터)
-- KEYS[2] = booked 키 (set, 멤버 = userId) : 1인 1예약
-- KEYS[3] = idem   키 (string) : 멱등성
-- ARGV[1] = userId
-- ARGV[2] = idem TTL(초)
--
-- 반환:  1 = 성공 / -1 = 중복요청 / -2 = 이미예약 / -3 = 품절(또는 미시드)

if redis.call('EXISTS', KEYS[3]) == 1 then
    return -1
end

if redis.call('SISMEMBER', KEYS[2], ARGV[1]) == 1 then
    return -2
end

local stock = tonumber(redis.call('GET', KEYS[1]))
if stock == nil or stock <= 0 then
    return -3
end

redis.call('DECR', KEYS[1])
redis.call('SADD', KEYS[2], ARGV[1])
redis.call('SET', KEYS[3], '1', 'EX', tonumber(ARGV[2]))
return 1
