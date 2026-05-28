-- V6: Relax token constraints for JWT-based auth
ALTER TABLE users ALTER COLUMN token DROP NOT NULL;
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_token_key;
