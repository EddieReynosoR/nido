
SET search_path TO nido;

ALTER TABLE users
    DROP COLUMN is_active,
    ADD COLUMN is_demo BOOLEAN NOT NULL DEFAULT FALSE;
