package com.proje.blokzincirbagisplatformu.support;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TestDatabaseProperties {

    private static final String TEST_DATABASE_NAME =
            "blokzincir_bagis_test_db";
    private static final Pattern POSTGRES_JDBC_URL = Pattern.compile(
            "^jdbc:postgresql://[^/]+/([^?]+)(?:\\?.*)?$");

    private TestDatabaseProperties() {
    }

    public static void register(DynamicPropertyRegistry registry) {
        String url = requiredEnvironmentVariable("TEST_DB_URL");
        String username = requiredEnvironmentVariable("TEST_DB_USERNAME");
        String password = requiredEnvironmentVariable("TEST_DB_PASSWORD");

        Matcher matcher = POSTGRES_JDBC_URL.matcher(url);
        if (!matcher.matches()
                || !TEST_DATABASE_NAME.equals(matcher.group(1))) {
            throw new IllegalStateException(
                    "TEST_DB_URL must point to the dedicated test database "
                            + TEST_DATABASE_NAME + ".");
        }

        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> username);
        registry.add("spring.datasource.password", () -> password);
        registry.add(
                "spring.datasource.hikari.connection-init-sql",
                () -> "DO $$ BEGIN IF current_database() <> '"
                        + TEST_DATABASE_NAME
                        + "' THEN RAISE EXCEPTION 'Wrong test database'; "
                        + "END IF; END $$");
    }

    public static void assertDedicatedDatabase(JdbcTemplate jdbcTemplate) {
        String databaseName = jdbcTemplate.queryForObject(
                "SELECT current_database()", String.class);
        if (!TEST_DATABASE_NAME.equals(databaseName)) {
            throw new IllegalStateException(
                    "Refusing to run tests outside the dedicated test database.");
        }
    }

    private static String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    name + " must be set for PostgreSQL integration tests.");
        }
        return value;
    }
}
