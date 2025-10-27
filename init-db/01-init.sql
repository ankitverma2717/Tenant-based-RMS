-- Initial Database Setup for Multi-Tenant Resource Management System
-- This script runs automatically when the PostgreSQL container starts for the first time

-- Enable UUID extension (useful for generating unique IDs)
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Create a public schema table to store tenant information
-- This table will be in the public schema and accessible to all
CREATE TABLE IF NOT EXISTS public.tenants (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE,
    schema_name VARCHAR(63) NOT NULL UNIQUE,
    max_users INTEGER NOT NULL DEFAULT 50,
    max_resources INTEGER NOT NULL DEFAULT 500,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE
);

-- Create an index on schema_name for faster lookups
CREATE INDEX IF NOT EXISTS idx_tenants_schema_name ON public.tenants(schema_name);
CREATE INDEX IF NOT EXISTS idx_tenants_active ON public.tenants(active);

-- Grant necessary permissions to the admin user
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO admin;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO admin;

-- Note: Schema creation is handled by the application code (TenantService)
-- No triggers needed for automatic schema creation

-- Optional: Insert a sample tenant for testing (you can remove this later)
-- INSERT INTO public.tenants (name, schema_name)
-- VALUES ('Demo Company', 'tenant_demo');

COMMENT ON TABLE public.tenants IS 'Master table containing all tenant information';
COMMENT ON COLUMN public.tenants.schema_name IS 'PostgreSQL schema name for tenant-specific data isolation';
