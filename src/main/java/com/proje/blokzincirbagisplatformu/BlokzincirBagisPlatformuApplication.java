package com.proje.blokzincirbagisplatformu;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.core.env.MapPropertySource;

import java.util.Arrays;
import java.util.Map;

@SpringBootApplication
public class BlokzincirBagisPlatformuApplication {

    public static final String BOOTSTRAP_ARGUMENT = "--admin-bootstrap";
    public static final String BOOTSTRAP_MODE_PROPERTY =
            "app.admin-bootstrap-mode";
    public static final String BOOTSTRAP_CLI_ENABLED_PROPERTY =
            "app.admin-bootstrap-cli-enabled";

    public static void main(String[] args) {
        boolean bootstrapMode = isBootstrapMode(args);
        SpringApplication application = createApplication(args, bootstrapMode);
        ConfigurableApplicationContext context = application.run(
                Arrays.stream(args)
                        .filter(argument ->
                                !BOOTSTRAP_ARGUMENT.equals(argument))
                        .toArray(String[]::new)
        );

        if (bootstrapMode) {
            System.exit(SpringApplication.exit(context));
        }
    }

    static SpringApplication createApplication(String[] args) {
        return createApplication(args, isBootstrapMode(args));
    }

    private static SpringApplication createApplication(
            String[] args,
            boolean bootstrapMode
    ) {
        SpringApplication application =
                new SpringApplication(BlokzincirBagisPlatformuApplication.class);
        application.addInitializers(bootstrapModeInitializer(bootstrapMode));
        if (bootstrapMode) {
            application.setWebApplicationType(WebApplicationType.NONE);
        }
        return application;
    }

    static ApplicationContextInitializer<ConfigurableApplicationContext>
    bootstrapModeInitializer(boolean bootstrapMode) {
        return context -> context.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource(
                        "bootstrapMode",
                        Map.of(
                                BOOTSTRAP_MODE_PROPERTY, bootstrapMode,
                                BOOTSTRAP_CLI_ENABLED_PROPERTY, bootstrapMode
                        )
                ));
    }

    static boolean isBootstrapMode(String[] args) {
        return Arrays.stream(args)
                .anyMatch(BOOTSTRAP_ARGUMENT::equals);
    }

}
