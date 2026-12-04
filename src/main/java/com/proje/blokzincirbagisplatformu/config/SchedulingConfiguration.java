package com.proje.blokzincirbagisplatformu.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@Configuration
@EnableScheduling
@ConditionalOnProperty(
        name = "app.admin-bootstrap-mode",
        havingValue = "false",
        matchIfMissing = true
)
public class SchedulingConfiguration {
}
