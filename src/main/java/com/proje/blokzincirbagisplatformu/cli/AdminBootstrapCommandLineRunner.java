
package com.proje.blokzincirbagisplatformu.cli;

import com.proje.blokzincirbagisplatformu.BlokzincirBagisPlatformuApplication;
import com.proje.blokzincirbagisplatformu.service.AdminBootstrapService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;

@Component
@ConditionalOnProperty(
        name = BlokzincirBagisPlatformuApplication
                .BOOTSTRAP_CLI_ENABLED_PROPERTY,
        havingValue = "true"
)
public class AdminBootstrapCommandLineRunner
        implements ApplicationRunner, ExitCodeGenerator {

    private static final String SECRET_ENVIRONMENT_VARIABLE =
            "BOOTSTRAP_ADMIN_SECRET";

    private final AdminBootstrapService bootstrapService;
    private final BootstrapTerminal terminal;
    private int exitCode;

    public AdminBootstrapCommandLineRunner(
            AdminBootstrapService bootstrapService,
            BootstrapTerminal terminal
    ) {
        this.bootstrapService = bootstrapService;
        this.terminal = terminal;
    }

    @Override
    public void run(ApplicationArguments args) {
        runWithExpectedSecret(
                System.getenv(SECRET_ENVIRONMENT_VARIABLE)
        );
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }

    void runWithExpectedSecret(String expectedSecret) {
        if (expectedSecret == null || expectedSecret.isBlank()) {
            reject("Bootstrap secret is not configured.");
            return;
        }

        char[] suppliedSecret = null;
        byte[] expectedBytes = null;
        byte[] suppliedBytes = null;
        char[] signature = null;

        try {
            suppliedSecret = terminal.readSecret(
                    "Enter bootstrap secret: "
            );

            if (suppliedSecret == null) {
                reject("Bootstrap authentication failed.");
                return;
            }

            expectedBytes = expectedSecret.getBytes(
                    StandardCharsets.UTF_8
            );

            suppliedBytes = encodeSecret(suppliedSecret);

            if (!MessageDigest.isEqual(
                    expectedBytes, suppliedBytes)) {
                reject("Bootstrap authentication failed.");
                return;
            }

            String walletAddress = terminal.readLine(
                    "Target wallet address: "
            );

            AdminBootstrapService.Challenge challenge =
                    bootstrapService.createChallenge(walletAddress);

            terminal.println("Sign this message with MetaMask:");
            terminal.println(challenge.message());

            signature = terminal.readSecret(
                    "Enter the signature: "
            );

            if (signature == null || signature.length == 0) {
                reject("Bootstrap failed.");
                return;
            }

            bootstrapService.completeBootstrap(
                    walletAddress,
                    new String(signature)
            );

            terminal.println("Admin bootstrap completed.");
            exitCode = 0;

        } catch (IOException | RuntimeException exception) {
            reject("Bootstrap failed.");
        } finally {
            clear(suppliedSecret);
            clear(signature);
            clear(expectedBytes);
            clear(suppliedBytes);
        }
    }

    private void reject(String safeMessage) {
        terminal.error(safeMessage);
        exitCode = 1;
    }

    private static byte[] encodeSecret(char[] secret)
            throws IOException {

        ByteBuffer encoded = StandardCharsets.UTF_8
                .newEncoder()
                .encode(CharBuffer.wrap(secret));

        byte[] bytes = new byte[encoded.remaining()];
        encoded.get(bytes);

        if (encoded.hasArray()) {
            Arrays.fill(encoded.array(), (byte) 0);
        }

        return bytes;
    }

    private static void clear(char[] value) {
        if (value != null) {
            Arrays.fill(value, '\0');
        }
    }

    private static void clear(byte[] value) {
        if (value != null) {
            Arrays.fill(value, (byte) 0);
        }
    }
}

interface BootstrapTerminal {

    char[] readSecret(String prompt) throws IOException;

    String readLine(String prompt) throws IOException;

    void println(String message);

    void error(String message);
}

@Component
class SystemBootstrapTerminal implements BootstrapTerminal {

    private final BufferedReader reader =
            new BufferedReader(
                    new InputStreamReader(System.in)
            );

    @Override
    public char[] readSecret(String prompt) throws IOException {
        System.out.print(prompt);
        System.out.flush();

        String value = reader.readLine();

        return value == null ? null : value.toCharArray();
    }

    @Override
    public String readLine(String prompt) throws IOException {
        System.out.print(prompt);
        System.out.flush();

        return reader.readLine();
    }

    @Override
    public void println(String message) {
        System.out.println(message);
    }

    @Override
    public void error(String message) {
        System.err.println(message);
    }
}
