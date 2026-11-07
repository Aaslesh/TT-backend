package com.company.taskmanager.migration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertTrue;

class FlywayMigrationTest {

    @Test
    @DisplayName("Verify that all Flyway migration scripts (V1 through V8) execute without syntax errors")
    void flywayMigrationsExecuteSuccessfully() {
        DataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:flywaytest;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
                "sa",
                ""
        );

        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .load();

        int appliedMigrations = flyway.migrate().migrationsExecuted;
        assertTrue(appliedMigrations >= 8, "Expected at least 8 migration scripts to execute");
    }
}
