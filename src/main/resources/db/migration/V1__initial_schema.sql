
-- ==========================================
-- V1: Initial LabVault database schema
-- ==========================================

-- 1. USERS
CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

-- 2. LABS
CREATE TABLE labs (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    building VARCHAR(255) NOT NULL,
    description VARCHAR(1000),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

-- 3. EQUIPMENTS
CREATE TABLE equipments (
    id BIGSERIAL PRIMARY KEY,
    lab_id BIGINT NOT NULL REFERENCES labs(id),
    name VARCHAR(100) NOT NULL,
    description VARCHAR(1000),
    asset_tag VARCHAR(50) UNIQUE,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

-- 4. BOOKINGS
CREATE TABLE bookings (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    equipment_id BIGINT NOT NULL REFERENCES equipments(id),
    start_at TIMESTAMP NOT NULL,
    end_at TIMESTAMP NOT NULL CHECK (start_at < end_at),
    status VARCHAR(20) NOT NULL,
    request_note VARCHAR(1000),
    reviewed_by BIGINT REFERENCES users(id),
    reviewed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

-- ==========================================
-- INDEXES
-- ==========================================

CREATE INDEX idx_equipments_lab_id
    ON equipments(lab_id);

CREATE INDEX idx_bookings_user_id
    ON bookings(user_id);

CREATE INDEX idx_bookings_equipment_id
    ON bookings(equipment_id);

CREATE INDEX idx_bookings_status
    ON bookings(status);

CREATE INDEX idx_equipments_status
    ON equipments(status);
