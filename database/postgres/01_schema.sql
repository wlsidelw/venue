SET search_path TO public;

CREATE TABLE IF NOT EXISTS branch (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    address VARCHAR(255) NOT NULL,
    phone VARCHAR(255) NOT NULL,
    operating_start TIME NOT NULL,
    operating_end TIME NOT NULL,
    CONSTRAINT uk_branch_name UNIQUE (name),
    CONSTRAINT chk_branch_operating_window CHECK (operating_start <> operating_end)
);

CREATE TABLE IF NOT EXISTS room (
    id BIGSERIAL PRIMARY KEY,
    branch_id BIGINT NOT NULL REFERENCES branch (id),
    name VARCHAR(255) NOT NULL,
    capacity INTEGER NOT NULL,
    description VARCHAR(1000),
    minimum_minutes INTEGER NOT NULL,
    base_price NUMERIC(12, 2) NOT NULL,
    extra_unit_minutes INTEGER NOT NULL,
    extra_unit_price NUMERIC(12, 2) NOT NULL,
    cleaning_buffer_minutes INTEGER NOT NULL,
    CONSTRAINT uk_room_branch_name UNIQUE (branch_id, name),
    CONSTRAINT chk_room_capacity CHECK (capacity > 0),
    CONSTRAINT chk_room_minimum_minutes CHECK (minimum_minutes > 0),
    CONSTRAINT chk_room_base_price CHECK (base_price >= 0),
    CONSTRAINT chk_room_extra_unit_minutes CHECK (extra_unit_minutes > 0),
    CONSTRAINT chk_room_extra_unit_price CHECK (extra_unit_price >= 0),
    CONSTRAINT chk_room_cleaning_buffer CHECK (cleaning_buffer_minutes >= 0)
);

CREATE TABLE IF NOT EXISTS room_discount_rule (
    room_id BIGINT NOT NULL REFERENCES room (id) ON DELETE CASCADE,
    minimum_minutes INTEGER NOT NULL,
    discount_percent INTEGER NOT NULL,
    rule_label VARCHAR(255) NOT NULL,
    PRIMARY KEY (room_id, minimum_minutes),
    CONSTRAINT chk_discount_rule_minutes CHECK (minimum_minutes > 0),
    CONSTRAINT chk_discount_rule_percent CHECK (discount_percent BETWEEN 0 AND 100)
);

CREATE TABLE IF NOT EXISTS app_user (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password_hash VARCHAR(200) NOT NULL,
    role VARCHAR(30) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    branch_id BIGINT REFERENCES branch (id),
    CONSTRAINT uk_app_user_email UNIQUE (email),
    CONSTRAINT chk_app_user_role CHECK (role IN ('GUEST', 'CUSTOMER', 'BRANCH_ADMIN', 'OPERATOR')),
    CONSTRAINT chk_branch_admin_branch CHECK (
        (role = 'BRANCH_ADMIN' AND branch_id IS NOT NULL)
        OR (role <> 'BRANCH_ADMIN')
    )
);

CREATE TABLE IF NOT EXISTS reservation (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(255) NOT NULL,
    customer_id BIGINT NOT NULL REFERENCES app_user (id),
    room_id BIGINT NOT NULL REFERENCES room (id),
    start_at TIMESTAMP NOT NULL,
    end_at TIMESTAMP NOT NULL,
    total_minutes INTEGER NOT NULL,
    quoted_amount NUMERIC(12, 2) NOT NULL,
    final_amount NUMERIC(12, 2) NOT NULL,
    cancel_fee_amount NUMERIC(12, 2) NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    cancelled_at TIMESTAMP NULL,
    CONSTRAINT uk_reservation_code UNIQUE (code),
    CONSTRAINT chk_reservation_window CHECK (end_at > start_at),
    CONSTRAINT chk_reservation_total_minutes CHECK (total_minutes > 0),
    CONSTRAINT chk_reservation_quoted_amount CHECK (quoted_amount >= 0),
    CONSTRAINT chk_reservation_final_amount CHECK (final_amount >= 0),
    CONSTRAINT chk_reservation_cancel_fee CHECK (cancel_fee_amount >= 0),
    CONSTRAINT chk_reservation_status CHECK (status IN ('PENDING_PAYMENT', 'CONFIRMED', 'CANCELLED', 'COMPLETED')),
    CONSTRAINT chk_cancelled_at_consistency CHECK (
        (status = 'CANCELLED' AND cancelled_at IS NOT NULL)
        OR (status <> 'CANCELLED')
    )
);

CREATE TABLE IF NOT EXISTS payment_transaction (
    id BIGSERIAL PRIMARY KEY,
    reservation_id BIGINT NOT NULL REFERENCES reservation (id),
    amount NUMERIC(12, 2) NOT NULL,
    refunded_amount NUMERIC(12, 2) NOT NULL DEFAULT 0,
    payment_method VARCHAR(255) NOT NULL,
    external_reference VARCHAR(255) NOT NULL,
    status VARCHAR(30) NOT NULL,
    paid_at TIMESTAMP NULL,
    CONSTRAINT uk_payment_reservation UNIQUE (reservation_id),
    CONSTRAINT uk_payment_external_reference UNIQUE (external_reference),
    CONSTRAINT chk_payment_amount CHECK (amount >= 0),
    CONSTRAINT chk_payment_refunded_amount CHECK (refunded_amount >= 0 AND refunded_amount <= amount),
    CONSTRAINT chk_payment_status CHECK (status IN ('READY', 'PAID', 'PARTIALLY_REFUNDED', 'REFUNDED', 'FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_room_branch_id
    ON room (branch_id);

CREATE INDEX IF NOT EXISTS idx_app_user_role
    ON app_user (role);

CREATE INDEX IF NOT EXISTS idx_app_user_branch_id
    ON app_user (branch_id);

CREATE INDEX IF NOT EXISTS idx_reservation_customer_start_at
    ON reservation (customer_id, start_at DESC);

CREATE INDEX IF NOT EXISTS idx_reservation_room_start_at
    ON reservation (room_id, start_at);

CREATE INDEX IF NOT EXISTS idx_reservation_status_start_at
    ON reservation (status, start_at);

CREATE INDEX IF NOT EXISTS idx_reservation_room_active_window
    ON reservation (room_id, start_at, end_at)
    WHERE status IN ('PENDING_PAYMENT', 'CONFIRMED');

CREATE INDEX IF NOT EXISTS idx_payment_transaction_status
    ON payment_transaction (status);
