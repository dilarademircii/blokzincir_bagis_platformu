
package com.proje.blokzincirbagisplatformu.cli;

import com.proje.blokzincirbagisplatformu.BlokzincirBagisPlatformuApplication;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@ConditionalOnProperty(
        name = BlokzincirBagisPlatformuApplication.BOOTSTRAP_MODE_PROPERTY,
        havingValue = "true"
)
public class AdminBootstrapDatabaseGuard implements ApplicationRunner {

    private static final String REQUIRED_DATABASE =
            "blokzincir_bagis_test_db";

    private final JdbcTemplate jdbcTemplate;

    public AdminBootstrapDatabaseGuard(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        String currentDatabase = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        if (!REQUIRED_DATABASE.equals(currentDatabase)) {
            throw new IllegalStateException(
                    "Bootstrap refused: only the dedicated test database is allowed."
            );
        }

        System.out.println(
                "Bootstrap database safety check passed."
        );
    }
}
