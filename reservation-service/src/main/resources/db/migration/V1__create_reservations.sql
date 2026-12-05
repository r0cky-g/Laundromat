CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TYPE machine_type AS ENUM ('WASHER', 'DRYER');
CREATE TYPE reservation_status AS ENUM ('PENDING_PAYMENT', 'CONFIRMED', 'CANCELLED', 'FINISHED');

CREATE TABLE reservations (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    account_id VARCHAR(20) NOT NULL,
    machine_id INT NOT NULL,
    machine_type machine_type NOT NULL,

    start_time TIMESTAMPTZ NOT NULL,
    end_time TIMESTAMPTZ NOT NULL,

    subtotal NUMERIC(10, 2) NOT NULL,
    tax_rate INT NOT NULL,
    tax_amount NUMERIC(10, 2) NOT NULL,
    total NUMERIC(10, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    
    status reservation_status NOT NULL,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    
    CONSTRAINT valid_reservation_time
        CHECK (end_time > start_time),

    CONSTRAINT no_overlapping_reservations
        EXCLUDE USING GIST (
            machine_id WITH =,
            tstzrange(start_time, end_time, '[)') WITH &&
        )
        WHERE (status IN ('PENDING_PAYMENT', 'CONFIRMED'))
);
	
CREATE INDEX idx_reservations_account_status_start
    ON reservations (account_id, status, start_time DESC);

CREATE INDEX idx_reservations_machine_status_start
    ON reservations (machine_id, status, start_time DESC);

CREATE INDEX IF NOT EXISTS idx_reservations_confirmed_end
    ON reservations (end_time)
    WHERE status = 'CONFIRMED';

CREATE INDEX IF NOT EXISTS idx_reservations_pending_created
    ON reservations (created_at)
    WHERE status = 'PENDING_PAYMENT';