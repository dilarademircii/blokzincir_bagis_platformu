package com.proje.blokzincirbagisplatformu.cli;

import com.proje.blokzincirbagisplatformu.config.SchedulingConfiguration;
import com.proje.blokzincirbagisplatformu.service.AdminBootstrapService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapCommandLineRunnerTest {

    private static final String EXPECTED_SECRET = "correct-secret";
    private static final String WALLET =
            "0x1111111111111111111111111111111111111111";
    private static final String SIGNATURE = "wallet-signature";

    @Mock
    private AdminBootstrapService bootstrapService;

    private FakeTerminal terminal;
    private AdminBootstrapCommandLineRunner runner;

    @BeforeEach
    void setUp() {
        terminal = new FakeTerminal();
        runner = new AdminBootstrapCommandLineRunner(
                bootstrapService, terminal);
    }

    @Test
    void missingSecretIsRejectedWithoutPromptOrServiceCall() {
        runner.runWithExpectedSecret(null);

        assertEquals(1, runner.getExitCode());
        assertEquals(List.of("Bootstrap secret is not configured."),
                terminal.errors);
        assertFalse(terminal.prompts.stream()
                .anyMatch(prompt -> prompt.contains("secret")));
        verify(bootstrapService, never()).createChallenge(WALLET);
    }

    @Test
    void emptySecretIsRejectedWithoutServiceCall() {
        runner.runWithExpectedSecret("  ");

        assertEquals(1, runner.getExitCode());
        verify(bootstrapService, never()).createChallenge(WALLET);
    }

    @Test
    void wrongSecretIsRejectedBeforeChallengeCreation() {
        terminal.secrets.add("wrong-secret".toCharArray());

        runner.runWithExpectedSecret(EXPECTED_SECRET);

        assertEquals(1, runner.getExitCode());
        assertEquals(List.of("Bootstrap authentication failed."),
                terminal.errors);
        verify(bootstrapService, never()).createChallenge(WALLET);
        assertFalse(terminal.output.toString().contains(EXPECTED_SECRET));
        assertFalse(terminal.output.toString().contains("wrong-secret"));
    }

    @Test
    void correctSecretRunsChallengeAndCompletesBootstrap() {
        terminal.secrets.add(EXPECTED_SECRET.toCharArray());
        terminal.secrets.add(SIGNATURE.toCharArray());
        terminal.lines.add(WALLET);
        var challenge = new AdminBootstrapService.Challenge(
                "Bootstrap challenge message",
                LocalDateTime.now().plusMinutes(5));
        when(bootstrapService.createChallenge(WALLET))
                .thenReturn(challenge);

        runner.runWithExpectedSecret(EXPECTED_SECRET);

        assertEquals(0, runner.getExitCode());
        verify(bootstrapService).createChallenge(WALLET);
        verify(bootstrapService).completeBootstrap(WALLET, SIGNATURE);
        assertEquals(List.of(
                "Enter bootstrap secret: ",
                "Target wallet address: ",
                "Enter the signature: "
        ), terminal.prompts);
        assertFalse(terminal.output.toString().contains(EXPECTED_SECRET));
        assertFalse(terminal.output.toString().contains(SIGNATURE));
    }

    @Test
    void serviceFailureReturnsFailureWithoutPrintingExceptionDetails() {
        terminal.secrets.add(EXPECTED_SECRET.toCharArray());
        terminal.lines.add(WALLET);
        when(bootstrapService.createChallenge(WALLET))
                .thenThrow(new IllegalStateException("sensitive details"));

        runner.runWithExpectedSecret(EXPECTED_SECRET);

        assertEquals(1, runner.getExitCode());
        assertEquals(List.of("Bootstrap failed."), terminal.errors);
        assertFalse(terminal.output.toString().contains("sensitive details"));
    }

    @Test
    void bootstrapProfileDisablesSchedulingAndAddsRunnerOnlyInBootstrapMode() {
        new ApplicationContextRunner()
                .withUserConfiguration(ConditionalComponents.class)
                .run(context -> {
                    assertFalse(context.containsBean(
                            "adminBootstrapCommandLineRunner"));
                    assertEquals(1, context.getBeanNamesForType(
                            ScheduledAnnotationBeanPostProcessor.class).length);
                });

        new ApplicationContextRunner()
                .withUserConfiguration(ConditionalComponents.class)
                .withPropertyValues(
                        "app.admin-bootstrap-mode=true",
                        "app.admin-bootstrap-cli-enabled=true",
                        "spring.profiles.active=admin-bootstrap")
                .run(context -> {
                    assertEquals(1, context.getBeansOfType(
                            AdminBootstrapCommandLineRunner.class).size());
                    assertFalse(context.getBeanNamesForType(
                            ScheduledAnnotationBeanPostProcessor.class).length
                            > 0);
                });
    }

    @Test
    void bootstrapModeWithoutCliFlagDisablesSchedulingWithoutRunningCli() {
        new ApplicationContextRunner()
                .withUserConfiguration(ConditionalComponents.class)
                .withPropertyValues("app.admin-bootstrap-mode=true")
                .run(context -> {
                    assertEquals(0, context.getBeansOfType(
                            AdminBootstrapCommandLineRunner.class).size());
                    assertFalse(context.getBeanNamesForType(
                            ScheduledAnnotationBeanPostProcessor.class).length
                            > 0);
                });
    }

    @Test
    void normalProfileEnablesSchedulingButDoesNotCreateBootstrapRunner() {
        new ApplicationContextRunner()
                .withUserConfiguration(ConditionalComponents.class)
                .withPropertyValues("app.admin-bootstrap-mode=false")
                .run(context -> {
                    assertEquals(0, context.getBeansOfType(
                            AdminBootstrapCommandLineRunner.class).size());
                    assertEquals(1, context.getBeanNamesForType(
                            ScheduledAnnotationBeanPostProcessor.class).length);
                });
    }

    @Test
    void bootstrapProfileAloneDoesNotActivateBootstrapRunner() {
        new ApplicationContextRunner()
                .withUserConfiguration(ConditionalComponents.class)
                .withPropertyValues("spring.profiles.active=admin-bootstrap")
                .run(context -> {
                    assertEquals(0, context.getBeansOfType(
                            AdminBootstrapCommandLineRunner.class).size());
                    assertEquals(1, context.getBeanNamesForType(
                            ScheduledAnnotationBeanPostProcessor.class).length);
                });
    }

    @Configuration(proxyBeanMethods = false)
    @Import({
            AdminBootstrapCommandLineRunner.class,
            SchedulingConfiguration.class
    })
    static class ConditionalComponents {

        @Bean
        AdminBootstrapService adminBootstrapService() {
            return org.mockito.Mockito.mock(AdminBootstrapService.class);
        }

        @Bean
        BootstrapTerminal bootstrapTerminal() {
            return new FakeTerminal();
        }
    }

    private static final class FakeTerminal implements BootstrapTerminal {

        private final Deque<char[]> secrets = new ArrayDeque<>();
        private final Deque<String> lines = new ArrayDeque<>();
        private final List<String> prompts = new ArrayList<>();
        private final List<String> errors = new ArrayList<>();
        private final StringBuilder output = new StringBuilder();

        @Override
        public char[] readSecret(String prompt) throws IOException {
            prompts.add(prompt);
            return secrets.isEmpty() ? null : secrets.removeFirst();
        }

        @Override
        public String readLine(String prompt) throws IOException {
            prompts.add(prompt);
            return lines.isEmpty() ? null : lines.removeFirst();
        }

        @Override
        public void println(String message) {
            output.append(message).append('\n');
        }

        @Override
        public void error(String message) {
            errors.add(message);
        }
    }
}
