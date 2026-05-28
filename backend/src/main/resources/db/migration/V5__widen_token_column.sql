-- V5: Widen token column to support JWT tokens (typically 300+ chars)
ALTER TABLE users ALTER COLUMN token TYPE TEXT;
