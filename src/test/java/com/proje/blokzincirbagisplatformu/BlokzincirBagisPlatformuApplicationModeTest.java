package com.proje.blokzincirbagisplatformu;

import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BlokzincirBagisPlatformuApplicationModeTest {

    @Test
    void normalModeKeepsServletWebApplicationAndNoBootstrapProfile() {
        var application =
                BlokzincirBagisPlatformuApplication.createApplication(
                        new String[0]);

        assertEquals(WebApplicationType.SERVLET,
                application.getWebApplicationType());
        assertEquals(0, application.getAdditionalProfiles().size());
    }

    @Test
    void explicitBootstrapArgumentSelectsNonWebModeBeforeContextStarts() {
        var application =
                BlokzincirBagisPlatformuApplication.createApplication(
                        new String[]{"--admin-bootstrap"});

        assertEquals(WebApplicationType.NONE,
                application.getWebApplicationType());
        assertEquals(0, application.getAdditionalProfiles().size());
    }

    @Test
    void bootstrapArgumentEnablesBootstrapModeAndCliTogether() {
        var context = new AnnotationConfigApplicationContext();
        BlokzincirBagisPlatformuApplication
                .bootstrapModeInitializer(true).initialize(context);

        assertEquals(
                "true",
                context.getEnvironment().getProperty(
                        BlokzincirBagisPlatformuApplication
                                .BOOTSTRAP_MODE_PROPERTY));
        assertEquals(
                "true",
                context.getEnvironment().getProperty(
                        BlokzincirBagisPlatformuApplication
                                .BOOTSTRAP_CLI_ENABLED_PROPERTY));
        context.close();
    }

    @Test
    void bootstrapModeRequiresTheExactSpecialArgument() {
        org.junit.jupiter.api.Assertions.assertTrue(
                BlokzincirBagisPlatformuApplication.isBootstrapMode(
                        new String[]{"--admin-bootstrap"}));
        org.junit.jupiter.api.Assertions.assertFalse(
                BlokzincirBagisPlatformuApplication.isBootstrapMode(
                        new String[]{"--admin-bootstrap=false"}));
        org.junit.jupiter.api.Assertions.assertFalse(
                BlokzincirBagisPlatformuApplication.isBootstrapMode(
                        new String[0]));
    }

    @Test
    void explicitModeOverridesUntrustedBootstrapProperties() {
        var context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(
                new MapPropertySource(
                        "external",
                        Map.<String, Object>of(
                                BlokzincirBagisPlatformuApplication
                                        .BOOTSTRAP_MODE_PROPERTY,
                                true
                        )));

        BlokzincirBagisPlatformuApplication
                .bootstrapModeInitializer(false).initialize(context);

        assertEquals(
                "false",
                context.getEnvironment().getProperty(
                        BlokzincirBagisPlatformuApplication
                                .BOOTSTRAP_MODE_PROPERTY));
        context.close();
    }
}
