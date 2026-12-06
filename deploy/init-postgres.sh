#!/usr/bin/env bash
set -euo pipefail

# Set up the three application databases on the first start.
psql --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -v ON_ERROR_STOP=1 -v app_password="$POSTGRES_APP_PASSWORD" <<'SQL'
CREATE ROLE laundry_app LOGIN PASSWORD :'app_password';
ALTER DATABASE laundromat OWNER TO laundry_app;
CREATE DATABASE reservation_db OWNER laundry_app;
CREATE DATABASE payment_db OWNER laundry_app;
SQL
