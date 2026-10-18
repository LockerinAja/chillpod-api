-- ==========================================
-- 1. USERS
-- ==========================================
CREATE TABLE IF NOT EXISTS public.users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    hash_password VARCHAR(255) NOT NULL,
    phone VARCHAR(20),
    is_validated BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    role VARCHAR(20) NOT NULL DEFAULT 'USER',

    CONSTRAINT chk_users_role
        CHECK (role IN ('USER', 'ADMIN'))
);


-- ==========================================
-- 2. DEVICES
-- ==========================================
CREATE TABLE IF NOT EXISTS public.devices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    device_name VARCHAR(100) NOT NULL,
    device_type VARCHAR(50) NOT NULL,
    token_hash VARCHAR(255) UNIQUE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    last_seen_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);


-- ==========================================
-- 3. LOCKER COMPARTMENTS
-- ==========================================
CREATE TABLE IF NOT EXISTS public.locker_compartments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    compartment_number INTEGER NOT NULL,
    device_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    door_status VARCHAR(20) NOT NULL DEFAULT 'CLOSED',
    temperature_c REAL,
    humidity REAL,
    package_detected BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_compartments_device
        FOREIGN KEY (device_id)
        REFERENCES public.devices(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_compartment_status
        CHECK (status IN (
            'AVAILABLE', 'OCCUPIED', 'RESERVED', 'MAINTENANCE'
        )),

    CONSTRAINT chk_door_status
        CHECK (door_status IN ('OPEN', 'CLOSED', 'LOCKED', 'UNLOCKED')),

    CONSTRAINT chk_humidity
        CHECK (humidity IS NULL OR humidity BETWEEN 0 AND 100)
);


-- ==========================================
-- 4. PACKAGES
-- ==========================================
CREATE TABLE IF NOT EXISTS public.packages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    compartment_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    booked_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    pickedup_at TIMESTAMPTZ,

    CONSTRAINT fk_packages_user
        FOREIGN KEY (user_id)
        REFERENCES public.users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_packages_compartment
        FOREIGN KEY (compartment_id)
        REFERENCES public.locker_compartments(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_package_status
        CHECK (status IN (
            'PENDING', 'STORED', 'PICKED_UP', 'CANCELLED', 'EXPIRED'
        )),

    CONSTRAINT chk_package_pickup_time
        CHECK (pickedup_at IS NULL OR pickedup_at >= booked_at)
);


-- ==========================================
-- 5. CREDENTIALS
-- ==========================================
CREATE TABLE IF NOT EXISTS public.credentials (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    package_id UUID NOT NULL,
    pin_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,

    CONSTRAINT fk_credentials_package
        FOREIGN KEY (package_id)
        REFERENCES public.packages(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_credentials_pin_hash
        UNIQUE (pin_hash)
);


-- ==========================================
-- INDEXES FOR FOREIGN KEYS
-- ==========================================
CREATE INDEX IF NOT EXISTS idx_compartments_device_id
    ON public.locker_compartments(device_id);

CREATE INDEX IF NOT EXISTS idx_packages_user_id
    ON public.packages(user_id);

CREATE INDEX IF NOT EXISTS idx_packages_compartment_id
    ON public.packages(compartment_id);

CREATE INDEX IF NOT EXISTS idx_credentials_package_id
    ON public.credentials(package_id);

-- Index for common package queries
CREATE INDEX IF NOT EXISTS idx_packages_status
    ON public.packages(status);

CREATE INDEX IF NOT EXISTS idx_credentials_active_expiry
    ON public.credentials(is_active, expires_at);