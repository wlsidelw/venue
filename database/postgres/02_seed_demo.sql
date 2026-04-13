SET search_path TO public;

CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO branch (name, address, phone, operating_start, operating_end)
VALUES
    ('Hongdae Music Hub', '서울 마포구 와우산로 00', '02-123-4567', '10:00', '23:00'),
    ('Gangnam Party Studio', '서울 강남구 테헤란로 00', '02-987-6543', '09:00', '23:00')
ON CONFLICT (name) DO UPDATE
SET
    address = EXCLUDED.address,
    phone = EXCLUDED.phone,
    operating_start = EXCLUDED.operating_start,
    operating_end = EXCLUDED.operating_end;

INSERT INTO room (
    branch_id,
    name,
    capacity,
    description,
    minimum_minutes,
    base_price,
    extra_unit_minutes,
    extra_unit_price,
    cleaning_buffer_minutes
)
VALUES
    (
        (SELECT id FROM branch WHERE name = 'Hongdae Music Hub'),
        'Vocal Room A',
        4,
        '소규모 모임과 노래방 이용에 맞춘 기본형 룸',
        60,
        25000,
        10,
        4000,
        10
    ),
    (
        (SELECT id FROM branch WHERE name = 'Hongdae Music Hub'),
        'Party Room B',
        8,
        '생일 파티와 단체 대여를 위한 중형 룸',
        90,
        48000,
        10,
        5000,
        15
    ),
    (
        (SELECT id FROM branch WHERE name = 'Gangnam Party Studio'),
        'Studio C',
        12,
        '촬영과 리허설을 함께 소화할 수 있는 대형 공간',
        120,
        90000,
        10,
        7000,
        20
    )
ON CONFLICT (branch_id, name) DO UPDATE
SET
    capacity = EXCLUDED.capacity,
    description = EXCLUDED.description,
    minimum_minutes = EXCLUDED.minimum_minutes,
    base_price = EXCLUDED.base_price,
    extra_unit_minutes = EXCLUDED.extra_unit_minutes,
    extra_unit_price = EXCLUDED.extra_unit_price,
    cleaning_buffer_minutes = EXCLUDED.cleaning_buffer_minutes;

INSERT INTO room_discount_rule (room_id, minimum_minutes, discount_percent, rule_label)
VALUES
    ((SELECT id FROM room WHERE name = 'Vocal Room A'), 120, 10, '2시간 이상 10% 할인'),
    ((SELECT id FROM room WHERE name = 'Vocal Room A'), 180, 15, '3시간 이상 15% 할인'),
    ((SELECT id FROM room WHERE name = 'Party Room B'), 180, 8, '3시간 이상 8% 할인'),
    ((SELECT id FROM room WHERE name = 'Party Room B'), 240, 12, '4시간 이상 12% 할인'),
    ((SELECT id FROM room WHERE name = 'Studio C'), 180, 7, '3시간 이상 7% 할인'),
    ((SELECT id FROM room WHERE name = 'Studio C'), 300, 15, '5시간 이상 15% 할인')
ON CONFLICT (room_id, minimum_minutes) DO UPDATE
SET
    discount_percent = EXCLUDED.discount_percent,
    rule_label = EXCLUDED.rule_label;

INSERT INTO app_user (name, email, password_hash, role, enabled, branch_id)
VALUES
    (
        '고객 사용자',
        'customer@example.com',
        crypt('password', gen_salt('bf', 10)),
        'CUSTOMER',
        TRUE,
        NULL
    ),
    (
        '홍대 지점 관리자',
        'branch.admin@example.com',
        crypt('password', gen_salt('bf', 10)),
        'BRANCH_ADMIN',
        TRUE,
        (SELECT id FROM branch WHERE name = 'Hongdae Music Hub')
    ),
    (
        '플랫폼 운영자',
        'operator@example.com',
        crypt('password', gen_salt('bf', 10)),
        'OPERATOR',
        TRUE,
        NULL
    )
ON CONFLICT (email) DO UPDATE
SET
    name = EXCLUDED.name,
    password_hash = EXCLUDED.password_hash,
    role = EXCLUDED.role,
    enabled = EXCLUDED.enabled,
    branch_id = EXCLUDED.branch_id;

INSERT INTO reservation (
    code,
    customer_id,
    room_id,
    start_at,
    end_at,
    total_minutes,
    quoted_amount,
    final_amount,
    cancel_fee_amount,
    status,
    created_at,
    cancelled_at
)
VALUES
    (
        'RSV-DEMO-0001',
        (SELECT id FROM app_user WHERE email = 'customer@example.com'),
        (SELECT id FROM room WHERE name = 'Vocal Room A'),
        date_trunc('day', now()) + INTERVAL '1 day 18 hour',
        date_trunc('day', now()) + INTERVAL '1 day 20 hour',
        120,
        44100,
        44100,
        0,
        'CONFIRMED',
        now() - INTERVAL '1 day',
        NULL
    ),
    (
        'RSV-DEMO-0002',
        (SELECT id FROM app_user WHERE email = 'customer@example.com'),
        (SELECT id FROM room WHERE name = 'Party Room B'),
        date_trunc('day', now()) + INTERVAL '2 day 20 hour',
        date_trunc('day', now()) + INTERVAL '2 day 23 hour',
        180,
        85560,
        85560,
        0,
        'CONFIRMED',
        now() - INTERVAL '1 day',
        NULL
    )
ON CONFLICT (code) DO UPDATE
SET
    customer_id = EXCLUDED.customer_id,
    room_id = EXCLUDED.room_id,
    start_at = EXCLUDED.start_at,
    end_at = EXCLUDED.end_at,
    total_minutes = EXCLUDED.total_minutes,
    quoted_amount = EXCLUDED.quoted_amount,
    final_amount = EXCLUDED.final_amount,
    cancel_fee_amount = EXCLUDED.cancel_fee_amount,
    status = EXCLUDED.status,
    created_at = EXCLUDED.created_at,
    cancelled_at = EXCLUDED.cancelled_at;

INSERT INTO payment_transaction (
    reservation_id,
    amount,
    refunded_amount,
    payment_method,
    external_reference,
    status,
    paid_at
)
VALUES
    (
        (SELECT id FROM reservation WHERE code = 'RSV-DEMO-0001'),
        44100,
        0,
        'CARD',
        'DEMO-PAY-0001',
        'PAID',
        now() - INTERVAL '1 day'
    ),
    (
        (SELECT id FROM reservation WHERE code = 'RSV-DEMO-0002'),
        85560,
        0,
        'CARD',
        'DEMO-PAY-0002',
        'PAID',
        now() - INTERVAL '1 day'
    )
ON CONFLICT (reservation_id) DO UPDATE
SET
    amount = EXCLUDED.amount,
    refunded_amount = EXCLUDED.refunded_amount,
    payment_method = EXCLUDED.payment_method,
    external_reference = EXCLUDED.external_reference,
    status = EXCLUDED.status,
    paid_at = EXCLUDED.paid_at;
