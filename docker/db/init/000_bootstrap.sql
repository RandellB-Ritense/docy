-- db/init/000_bootstrap.sql
-- Runs once at container init, as superuser.

-- Extensions (needed for uuid_generate_v4 and vector(N))
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS vector;

-- Schemas
CREATE SCHEMA IF NOT EXISTS app;
CREATE SCHEMA IF NOT EXISTS rag;