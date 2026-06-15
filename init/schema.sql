-- =============================================
-- 초특가 숙소 선착순 예약 시스템 DDL
-- =============================================

-- import 세션의 클라이언트 charset을 utf8mb4로 강제한다.
-- (컨테이너 mysql 클라이언트가 로케일 부재로 latin1로 떨어져 한글이 깨지는 것을 방지)
SET NAMES utf8mb4;

CREATE DATABASE IF NOT EXISTS booking_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE booking_db;

-- 숙소
CREATE TABLE accommodations (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    name       VARCHAR(50)  NOT NULL,
    address    VARCHAR(255) NOT NULL,
    created_at DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id)
);

-- 룸 타입 (스탠다드, 디럭스, 스위트 등)
CREATE TABLE room_types (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    accommodation_id BIGINT       NOT NULL,
    name             VARCHAR(50)  NOT NULL,
    description      VARCHAR(255),
    base_price       INT          NOT NULL,
    created_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_accommodation_id (accommodation_id),
    CONSTRAINT fk_room_type_accommodation FOREIGN KEY (accommodation_id) REFERENCES accommodations(id)
);

-- 초특가 상품 (00시 오픈 이벤트 단위)
CREATE TABLE products (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    room_type_id BIGINT       NOT NULL,
    name         VARCHAR(100) NOT NULL,
    price        INT          NOT NULL,
    check_in_at  TIME         NOT NULL,
    check_out_at TIME         NOT NULL,
    total_stock  INT          NOT NULL DEFAULT 10,
    open_at      DATETIME     NOT NULL,
    close_at     DATETIME     NOT NULL,
    created_at   DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at   DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_room_type_id (room_type_id),
    CONSTRAINT fk_product_room_type FOREIGN KEY (room_type_id) REFERENCES room_types(id)
);

-- 사용자 (인증 제외, 포인트만 관리)
CREATE TABLE users (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    name          VARCHAR(50) NOT NULL,
    point_balance INT         NOT NULL DEFAULT 0,
    created_at    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id)
);

-- 예약 (주문)
CREATE TABLE bookings (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    idempotency_key VARCHAR(64) NOT NULL,
    user_id         BIGINT      NOT NULL,
    product_id      BIGINT      NOT NULL,
    status          VARCHAR(20) NOT NULL,
    total_amount    INT         NOT NULL,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_idempotency_key (idempotency_key),
    KEY idx_user_id (user_id),
    KEY idx_product_id (product_id),
    CONSTRAINT fk_booking_user    FOREIGN KEY (user_id)    REFERENCES users(id),
    CONSTRAINT fk_booking_product FOREIGN KEY (product_id) REFERENCES products(id)
);

-- 결제 (복합결제 가능 = 1 booking : N payments)
CREATE TABLE payments (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    booking_id        BIGINT       NOT NULL,
    payment_type      VARCHAR(20)  NOT NULL,
    amount            INT          NOT NULL,
    status            VARCHAR(20)  NOT NULL,
    pg_transaction_id VARCHAR(100),
    created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_booking_id (booking_id),
    CONSTRAINT fk_payment_booking FOREIGN KEY (booking_id) REFERENCES bookings(id)
);

-- =============================================
-- 초기 데이터 (로컬 테스트용)
-- =============================================

INSERT INTO accommodations (name, address) VALUES
    ('그랜드 하얏트 호텔', '서울특별시 중구 을지로 100'),
    ('부산 오션뷰 리조트', '부산광역시 해운대구 해운대해변로 200');

INSERT INTO room_types (accommodation_id, name, description, base_price) VALUES
    (1, '스탠다드룸',  '편안한 기본 객실',           150000),
    (1, '디럭스룸',   '도심 전망의 넓은 객실',        250000),
    (1, '스위트룸',   '최고급 시설의 스위트 객실',     500000),
    (2, '오션뷰룸',   '바다가 보이는 전망 객실',       300000),
    (2, '패밀리룸',   '가족 여행에 최적화된 객실',     350000);

INSERT INTO users (name, point_balance) VALUES
    ('안지해', 100000),
    ('박지해', 50000),
    ('이지해', 200000),
    ('김지해', 0),
    ('최지해', 500000);

-- 현재 시각 기준으로 바로 테스트 가능한 오픈 상품
INSERT INTO products (room_type_id, name, price, check_in_at, check_out_at, total_stock, open_at, close_at) VALUES
    (1, '[초특가] 그랜드서울 스탠다드룸 1박', 99000,
     '15:00:00',
     '11:00:00',
     10,
     DATE_SUB(NOW(), INTERVAL 1 MINUTE),  -- 이미 오픈된 상태
     DATE_ADD(CURDATE(), INTERVAL 7 DAY)),

    (4, '[초특가] 부산 오션뷰룸 1박', 199000,
     '15:00:00',
     '11:00:00',
     10,
     DATE_SUB(NOW(), INTERVAL 1 MINUTE),  -- 이미 오픈된 상태
     DATE_ADD(CURDATE(), INTERVAL 14 DAY));
