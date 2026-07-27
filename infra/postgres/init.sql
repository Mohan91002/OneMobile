-- Bootstraps the three logical databases (database-per-service). For LOCAL DEV these live in one
-- Postgres instance for convenience; in production each is its own cluster. Credentials here MUST
-- match the values in .env.
CREATE ROLE orders   WITH LOGIN PASSWORD 'orders_pw';
CREATE DATABASE onemobile_orders   OWNER orders;

CREATE ROLE payments WITH LOGIN PASSWORD 'payments_pw';
CREATE DATABASE onemobile_payments OWNER payments;

CREATE ROLE keycloak WITH LOGIN PASSWORD 'keycloak_pw';
CREATE DATABASE keycloak OWNER keycloak;
