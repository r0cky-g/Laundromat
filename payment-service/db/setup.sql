-- Run once in pgAdmin (Query Tool) connected as the postgres superuser.
-- Replace the password, and set the same value in the PAYMENT_DB_PASSWORD environment variable.
CREATE USER payment_service WITH PASSWORD 'choose-a-password';
CREATE DATABASE payment_db OWNER payment_service;
