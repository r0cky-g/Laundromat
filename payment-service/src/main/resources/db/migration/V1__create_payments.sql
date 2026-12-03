CREATE TABLE payments (
    payment_id     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id     VARCHAR(20)   NOT NULL,
    reservation_id BIGINT        NOT NULL,
    amount         NUMERIC(10,2) NOT NULL,
    currency	   VARCHAR(3)	 NOT NULL,
    status         VARCHAR(20)   NOT NULL,
    created_at     TIMESTAMP     NOT NULL DEFAULT NOW(),
    refunded_at    TIMESTAMP,
    CONSTRAINT valid_amount CHECK (amount > 0),
    CONSTRAINT valid_status CHECK (status IN ('SUCCESS', 'DECLINED', 'REFUNDED'))
);

CREATE INDEX idx_payments_reservation_id ON payments (reservation_id);
CREATE INDEX idx_payments_account_id ON payments (account_id);

-- FR-36: at most one SUCCESS payment per reservation, enforced by the database.
-- A refunded payment is no longer SUCCESS, so the reservation can be paid again.
CREATE UNIQUE INDEX uq_one_success_per_reservation
    ON payments (reservation_id) WHERE status = 'SUCCESS';
