# 초특가 숙소 선착순 예약 시스템

00시 오픈 순간 특정 상품에 트래픽이 폭발하는 **선착순 예약**을, **초과판매 0**을 보장하면서 처리하는 백엔드 시스템.

핵심은 두 가지다.
1. **정확성** — 재고 10개에 수천 요청이 와도 정확히 10건만 성공 (oversell 0).
2. **확장성** — 오픈 순간의 쓰기 폭발을 DB가 직접 맞지 않게 한다.

> 설계 과정의 기술적 판단·트레이드오프·선택 근거는 **[DECISIONS.md](./DECISIONS.md)** 에 별도 정리.

---

## 기술 스택

| 구분 | 기술 |
|---|---|
| Language / Framework | Java 17, Spring Boot 3.5 |
| Persistence | Spring Data JPA, QueryDSL, MySQL 8.0 |
| Cache / Concurrency | Redis 7.2, Redisson (Lua 실행 · 재고 카운터) |
| Build | Gradle |
| Test | JUnit 5, Testcontainers |
| Infra | Docker Compose |

---

## 아키텍처

```
   GET /api/checkout ─────────▶ CheckoutService ──▶ 상품정보 + 가용포인트 + 잔여재고(조회 전용, 재고 차감 X)

                              ┌──────────────────────────────────────────────┐
   POST /api/bookings         │              BookingService                  │
   (Idempotency-Key)  ───────▶│                                              │
                              │  ① 재고 선점  reserve.lua (Redis, 원자) ────────┼──▶ [Redis] stock / idem / booked
                              │     · 멱등성 · 1인1예약 · 재고 DECR               │      └ 실패 → 990건 fast-reject (DB/결제 미접근)
                              │  ──────────────────────────────────────────  │
                              │  ② 상품 로드 + 복합결제 검증(PaymentValidator)    │
                              │  ③ 외부결제 승인(트랜잭션 밖)  PaymentStrategy ────┼──▶ [PaymentGateway] PG / Y_PAY (Mock)
                              │  ④ 단일 트랜잭션 confirm() (@Transactional) ────┼──▶ [MySQL] users 포인트 차감(FOR UPDATE)
                              │       포인트 차감 + Booking + Payment INSERT    │           + bookings + payments INSERT
                              └──────────────────────────────────────────────┘
                                         │ 실패 시 보상: 외부결제 refund + 재고 release.lua
                                         │           (포인트는 트랜잭션 롤백으로 자동 복구)
                                         ▼
                              201 CREATED

   [Scheduler] ProductOpenScheduler (1분 주기)
      오픈 임박 상품(open_at <= now + 리드타임)의 재고를 setIfAbsent 로 Redis에 미리 시드
```

**흐름 요약**: 재고 선점(Redis Lua, fast-reject) → 복합결제 검증 → 외부결제 승인(트랜잭션 밖) → **포인트 차감 + Booking/Payment INSERT를 단일 트랜잭션**으로 확정. 실패 시 외부결제 환불 + 재고 선점을 보상한다(포인트는 롤백으로 자동 복구). 비동기 큐를 두지 않은 이유는 [DECISIONS §3](./DECISIONS.md) 참고.

---

## 실행 방법

### 1) Docker Compose (권장)

MySQL · Redis · App을 한 번에 띄운다.

```bash
docker compose up --build
```

- MySQL: `localhost:3306` (DB `booking_db`, user `booking` / `booking1234`)
- Redis: `localhost:6379`
- App: `http://localhost:8080`

MySQL은 최초 기동 시 `init/schema.sql`로 **테이블 + 초기 데이터**가 자동 생성된다.

### 2) 로컬 실행 (인프라만 Docker)

```bash
# 인프라만 먼저
docker compose up -d mysql redis

# 앱은 로컬에서
./gradlew bootRun
```

`application.yml`은 기본적으로 `localhost`의 MySQL/Redis를 바라본다.

---

## API

### 주문서 진입 (Checkout)

```
GET /api/checkout/{productId}?userId={id}
```

상품 정보 + 사용자 가용 포인트 + 현재 잔여 재고를 조회한다(조회 전용, 재고를 차감하지 않는다).

```bash
curl "http://localhost:8080/api/checkout/1?userId=1"
```

```json
{
  "productId": 1,
  "productName": "[초특가] 그랜드서울 스탠다드룸 1박",
  "price": 99000,
  "checkInAt": "2026-06-19T00:00:00",
  "checkOutAt": "2026-06-20T00:00:00",
  "availablePoint": 100000,
  "remainingStock": 10
}
```

> `remainingStock`은 Redis 카운터 값으로, 아직 시드 전이면 `null`일 수 있다.

### 예약 요청

```
POST /api/bookings
Header:  Idempotency-Key: <고유 키>     # 재시도/중복요청 식별
Content-Type: application/json
```

요청 바디 — 복합결제 가능(POINT + Y_PAY + PG). `payments` 금액 합계는 상품 가격과 일치해야 한다.

```json
{
  "userId": 1,
  "productId": 1,
  "payments": [
    { "type": "POINT", "amount": 50000 },
    { "type": "PG",    "amount": 49000 }
  ]
}
```

성공 응답 `201 Created` — 식별자로 멱등성 키를 함께 돌려준다.

```json
{
  "idempotencyKey": "abc-123",
  "status": "CONFIRMED",
  "totalAmount": 99000
}
```

#### 예시 (curl)

```bash
curl -X POST http://localhost:8080/api/bookings \
  -H "Idempotency-Key: req-0001" \
  -H "Content-Type: application/json" \
  -d '{
        "userId": 1,
        "productId": 1,
        "payments": [
          { "type": "POINT", "amount": 50000 },
          { "type": "PG",    "amount": 49000 }
        ]
      }'
```

#### 에러 응답

`{ "code": ..., "message": ... }` 형태. 주요 코드:

| HTTP | code | 상황 |
|---|---|---|
| 409 | `SOLD_OUT` | 재고 소진 |
| 409 | `ALREADY_BOOKED` | 이미 예약한 상품 (1인 1예약) |
| 409 | `PROCESSING` | 동일 멱등성 키 요청이 처리 중 (확정 전) |
| 400 | `INSUFFICIENT_POINT` | 포인트 잔액 부족 |
| 400 | `INVALID_PAYMENT_AMOUNT` | 결제 합계 ≠ 상품 가격 |
| 400 | `INVALID_PAYMENT_COMBINATION` | 주결제(카드/Y페이) 혼용 등 잘못된 조합 |
| 400 | `PRODUCT_NOT_OPEN` | 미오픈/마감 상품 |
| 404 | `PRODUCT_NOT_FOUND` / `USER_NOT_FOUND` | 대상 없음 |
| 502 | `PAYMENT_FAILED` | 외부 결제 실패 |
| 503 | `SERVICE_UNAVAILABLE` | Redis 장애 등 — fail-closed 거절 |

> 멱등성: 동일 `Idempotency-Key` 재요청 시 이미 확정된 예약이 있으면 **그 결과를 그대로 재현**(중복 예약·이중 결제 없음), 확정 전이면 `PROCESSING`(409).

---

## 도메인 모델

```
accommodations 1──N room_types 1──N products
users 1──N bookings N──1 products
bookings 1──N payments        (복합결제)
```

| 테이블 | 핵심 컬럼 / 제약 |
|---|---|
| `products` | `total_stock`, `open_at`, `close_at` (오픈 이벤트 단위) |
| `users` | `point_balance` (포인트 = DB source-of-truth) |
| `bookings` | `uk_idempotency_key` (멱등성), `status` |
| `payments` | `payment_type`(POINT/Y_PAY/PG), `pg_transaction_id` |

스키마와 초기 데이터는 [`init/schema.sql`](./init/schema.sql) 참고. JPA는 `ddl-auto: validate`로 **검증만** 하고 테이블 생성은 schema.sql이 담당한다.

---

## 동시성 전략 (요약)

| 메커니즘 | 역할 |
|---|---|
| **Redis Lua (`reserve.lua`)** | 재고 차감·멱등성·1인1예약을 원자적으로 처리. 분산락 불필요 |
| **DB 비관적 락 (`SELECT ... FOR UPDATE`)** | 포인트 동기 차감 직렬화 |
| **단일 `@Transactional` (`confirm`)** | 포인트 차감 + Booking/Payment INSERT 원자 커밋 → "돈 빠졌는데 예약 없음" 차단 |
| **`uk_idempotency_key`** | 동시 중복 요청의 중복 INSERT를 막는 최종 방어선 |

자세한 근거와 버린 대안은 [DECISIONS.md](./DECISIONS.md).

---

## 테스트

```bash
# 동시성 테스트 (Testcontainers로 실제 Redis 기동 — Docker 필요)
./gradlew test --tests "com.example.booking.bookings.reservation.ReservationConcurrencyTest"

# 외부결제 재시도 정책 테스트 (Redis/Docker 불필요)
./gradlew test --tests "com.example.booking.payments.gateway.RetryableGatewayExecutorTest"
```

검증 항목:
- 재고 10 + 서로 다른 유저 100명 동시 요청 → **정확히 10건 성공, 잔여 재고 0** (oversell 0)
- 같은 유저 동시 다발 요청 → **1건만 성공** (1인 1예약)
- 동일 멱등성 키 재요청 → 중복 선점 거부 (`DUPLICATE_REQUEST`)
- 외부결제 일시 실패 → 자동 재시도 후 성공 / 영구 실패(한도초과) → 재시도 없이 즉시 실패

> `BookingApplicationTests.contextLoads`는 `@SpringBootTest`라 MySQL/Redis 인프라가 떠 있어야 통과한다.

E2E(앱 기동 후 curl)로 추가 확인한 항목: 복합결제(POINT+PG) 정상 확정, 멱등 재요청 시 동일 응답·중복 INSERT/이중 차감 없음, 결제 조합·금액·포인트 검증 실패 시 **재고 자동 복구(보상)**.

---

## 디렉토리 구조

```
src/main/java/com/example/booking/
├─ bookings/
│  ├─ controller/   BookingController                       # POST /api/bookings
│  ├─ checkout/     CheckoutController/Service/Response      # GET /api/checkout
│  ├─ service/      BookingService(오케스트레이션) · BookingCommandService(@Transactional 확정)
│  ├─ reservation/  ReservationService(Lua 실행) · StockStore · RedisKeys · ReservationResult
│  ├─ dto/ · entity/ · repository/
├─ payments/        gateway/(외부결제 Mock) · strategy/(PaymentStrategy + 구현체 + Resolver) · validation/ · entity/
├─ users/           service/PointService(포인트 동기 차감) · entity/ · repository/
├─ products/        scheduler/ProductOpenScheduler(재고 시드) · service/ProductReader · entity/ · repository/
├─ accommodations/ · roomtypes/
└─ global/          exception/(ErrorCode·핸들러) · config/(Redisson)

src/main/resources/
├─ lua/             reserve.lua · release.lua
├─ application.yml · redisson.yml
init/schema.sql     # DDL + 초기 데이터
```

---

## 알려진 한계 (운영 전 보완 필요)

- **PG 연동은 Mock**: `PaymentGateway`/`MockPaymentGateway`로 흐름만 연결(항상 승인). 실제 연동 시 구현만 교체하면 된다. 환불 보상(`refund`)은 구조상 호출되나 Mock은 no-op.
- **Redis 내구성/HA**: 재고가 Redis source-of-truth이므로 운영 시 AOF(`appendfsync everysec`) + Sentinel/Cluster, 유실 시 DB `total_stock` 기준 재시드 권장. (현재 Redis 장애는 fail-closed 503으로 거절 — DECISIONS §11)
- **결제 복원력**: 외부결제 일시 장애 자동 재시도(`RetryableGatewayExecutor`)는 구현됨. 지속 장애 대비 **서킷 브레이커**와 엣지 **레이트 리미팅**은 전략으로만 명시(미구현). DECISIONS §10·§11.
- **상품 조회 캐싱**: 예약 시 상품 정보를 DB에서 직접 읽는다(선점 성공자에 한해 ~10건이라 부하는 작음). 필요 시 캐싱 여지.