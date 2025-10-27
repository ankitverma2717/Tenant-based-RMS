package com.example.rms.config;

import com.example.rms.util.Constants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Database initializer that creates the master schema tables on first startup
 * This is needed because Hibernate's ddl-auto doesn't work well with multi-tenancy
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DatabaseInitializer implements CommandLineRunner {

    private final DataSource dataSource;

    @Override
    public void run(String... args) {
        log.info("Initializing database schema...");
        initializeMasterSchema();
        log.info("Database schema initialization completed");
    }

    private void initializeMasterSchema() {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {

            // Set schema to public (master schema)
            connection.setSchema(Constants.MASTER_SCHEMA);

            // Create tenants table if it doesn't exist
            statement.execute(
                    "CREATE TABLE IF NOT EXISTS public.tenants (" +
                    "id BIGSERIAL PRIMARY KEY, " +
                    "name VARCHAR(255) NOT NULL UNIQUE, " +
                    "schema_name VARCHAR(255) NOT NULL UNIQUE, " +
                    "max_users INTEGER NOT NULL DEFAULT 50, " +
                    "max_resources INTEGER NOT NULL DEFAULT 500, " +
                    "active BOOLEAN NOT NULL DEFAULT true, " +
                    "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, " +
                    "updated_at TIMESTAMP, " +
                    "deleted BOOLEAN NOT NULL DEFAULT false" +
                    ")"
            );

            // Create indexes for better query performance
            statement.execute("CREATE INDEX IF NOT EXISTS idx_tenant_name ON public.tenants(name)");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_tenant_schema ON public.tenants(schema_name)");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_tenant_active ON public.tenants(active)");

            log.info("Master schema (public) initialized successfully");

        } catch (SQLException e) {
            log.error("Failed to initialize master schema", e);
            throw new RuntimeException("Failed to initialize database schema", e);
        }
    }
}
