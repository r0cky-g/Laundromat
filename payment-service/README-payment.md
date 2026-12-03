# Payment Service

Port 8083, PostgreSQL (payment_db), JWT-secured. Table created by Flyway (db/migration/V1__create_payments.sql).

## Local setup
1. In pgAdmin (as postgres) run db/setup.sql (change the password first).
2. Set environment variable PAYMENT_DB_PASSWORD to that password
   (Eclipse: Run > Run Configurations > PaymentServiceApplication > Environment).
   Optional: JWT_SECRET (same value as the Account Service).
3. Run PaymentServiceApplication. Expect: "Successfully applied 1 migration" then "Started PaymentServiceApplication".

## Endpoints
POST /api/payments               authenticated   {"reservationId":1001,"amount":12.50,"simulatedOutcome":"SUCCESS"}
GET  /api/payments               ADMIN
GET  /api/payments/{id}          ADMIN
POST /api/payments/{id}/refund   ADMIN

Errors: 400 invalid input, 401 no/invalid token, 403 not admin, 404 not found, 409 already paid / not refundable, 503 reservation service down.
