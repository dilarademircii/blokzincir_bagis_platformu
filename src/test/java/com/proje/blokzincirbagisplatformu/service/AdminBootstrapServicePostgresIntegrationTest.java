package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.model.AdminBootstrapState;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.AdminBootstrapStateRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.web3j.crypto.Credentials;
import org.web3j.crypto.Keys;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = "app.admin-bootstrap-mode=true")
@ActiveProfiles("test")
class AdminBootstrapServicePostgresIntegrationTest {

    private static final String TEST_DATABASE_NAME =
            "blokzincir_bagis_test_db";
    private static final Pattern POSTGRES_JDBC_URL = Pattern.compile(
            "^jdbc:postgresql://[^/]+/([^?]+)(?:\\?.*)?$");

    @Autowired
    private AdminBootstrapService bootstrapService;

    @Autowired
    private AdminBootstrapStateRepository stateRepository;

    @Autowired
    private KullaniciRepository kullaniciRepository;

    @Autowired
    private CuzdanRepository cuzdanRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private AdminBootstrapStateSnapshot originalState;
    private AdminBootstrapState state;
    private Kullanici user;
    private Cuzdan wallet;
    private Credentials credentials;

    @DynamicPropertySource
    static void requireDedicatedTestDatabase(
            DynamicPropertyRegistry registry
    ) {
        for (String variable : List.of(
                "TEST_DB_URL",
                "TEST_DB_USERNAME",
                "TEST_DB_PASSWORD")) {
            String value = System.getenv(variable);
            if (value == null || value.isBlank()) {
                throw new IllegalStateException(
                        variable + " must be set for PostgreSQL integration tests.");
            }
        }

        String jdbcUrl = System.getenv("TEST_DB_URL");
        Matcher matcher = POSTGRES_JDBC_URL.matcher(jdbcUrl);
        if (!matcher.matches()
                || !TEST_DATABASE_NAME.equals(matcher.group(1))) {
            throw new IllegalStateException(
                    "TEST_DB_URL must point to the dedicated test database.");
        }
    }

    @BeforeEach
    void setUp() throws Exception {
        assertPostgresTestDatabase();
        state = stateRepository.findById(1L).orElseThrow();
        originalState = new AdminBootstrapStateSnapshot(
                state.isConsumed(),
                state.getHedefCuzdanAdresi(),
                state.getNonce(),
                state.getChallengeOlusturulmaTarihi(),
                state.getChallengeSonaErmeTarihi()
        );
        resetBootstrapStateForTest();

        credentials = Credentials.create(Keys.createEcKeyPair());
        user = new Kullanici();
        user.setAd("Bootstrap integration");
        user.setSoyad("Test");
        user.setEmail("bootstrap-" + UUID.randomUUID() + "@example.test");
        user.setSifreHash("integration-test-hash");
        user.setRol(KullaniciRol.BAGISCI);
        user.setHesapDurumu(HesapDurumu.AKTIF);
        user = kullaniciRepository.saveAndFlush(user);

        wallet = new Cuzdan();
        wallet.setCuzdanAdresi(credentials.getAddress());
        wallet.setDurum(CuzdanDurumu.DOGRULANDI);
        wallet.setDogrulamaTarihi(LocalDateTime.now());
        wallet.setKullanici(user);
        wallet = cuzdanRepository.saveAndFlush(wallet);
    }

    @AfterEach
    void cleanUp() {
        if (wallet != null && wallet.getId() != null) {
            cuzdanRepository.deleteById(wallet.getId());
        }
        if (user != null && user.getId() != null) {
            kullaniciRepository.deleteById(user.getId());
        }
        if (state != null && originalState != null) {
            AdminBootstrapState persisted =
                    stateRepository.findById(1L).orElseThrow();
            persisted.setConsumed(originalState.consumed());
            persisted.setHedefCuzdanAdresi(
                    originalState.targetWalletAddress());
            persisted.setNonce(originalState.nonce());
            persisted.setChallengeOlusturulmaTarihi(
                    originalState.challengeCreatedAt());
            persisted.setChallengeSonaErmeTarihi(
                    originalState.challengeExpiresAt());
            stateRepository.saveAndFlush(persisted);
        }
    }

    @Test
    void successfulBootstrapPersistsAdministratorAndConsumedState() {
        AdminBootstrapService.Challenge challenge =
                bootstrapService.createChallenge(credentials.getAddress());

        bootstrapService.completeBootstrap(
                credentials.getAddress(),
                sign(challenge.message()));

        assertEquals(
                KullaniciRol.SISTEM_YONETICISI,
                kullaniciRepository.findById(user.getId())
                        .orElseThrow().getRol());
        AdminBootstrapState persisted =
                stateRepository.findById(1L).orElseThrow();
        assertTrue(persisted.isConsumed());
        assertNull(persisted.getNonce());
        assertTrue(challenge.expiresAt().isAfter(LocalDateTime.now()));
    }

    @Test
    void successfulChallengeCannotBeReused() {
        AdminBootstrapService.Challenge challenge =
                bootstrapService.createChallenge(credentials.getAddress());
        String signature = sign(challenge.message());

        bootstrapService.completeBootstrap(
                credentials.getAddress(), signature);

        assertThrows(IllegalStateException.class,
                () -> bootstrapService.completeBootstrap(
                        credentials.getAddress(), signature));
        assertEquals(
                KullaniciRol.SISTEM_YONETICISI,
                kullaniciRepository.findById(user.getId())
                        .orElseThrow().getRol());
        assertTrue(stateRepository.findById(1L).orElseThrow().isConsumed());
    }

    @Test
    void concurrentBootstrapRequestsSerializeOnPostgresStateRow()
            throws Exception {
        AdminBootstrapService.Challenge challenge =
                bootstrapService.createChallenge(credentials.getAddress());
        String signature = sign(challenge.message());
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        try {
            List<Future<BootstrapAttempt>> attempts = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                attempts.add(executor.submit(() -> {
                    try {
                        BootstrapAttempt attempt =
                                transactionTemplate.execute(status -> {
                                    Integer backendPid =
                                            jdbcTemplate.queryForObject(
                                                    "SELECT pg_backend_pid()",
                                                    Integer.class);
                                    ready.countDown();
                                    await(start);
                                    bootstrapService.completeBootstrap(
                                            credentials.getAddress(),
                                            signature);
                                    return new BootstrapAttempt(
                                            backendPid, true, null);
                                });
                        return attempt;
                    } catch (IllegalStateException exception) {
                        return new BootstrapAttempt(
                                null, false, exception.getClass());
                    }
                }));
            }

            assertTrue(ready.await(10, TimeUnit.SECONDS),
                    "Both PostgreSQL transactions should be ready.");
            start.countDown();
            BootstrapAttempt first = attempts.get(0).get(20, TimeUnit.SECONDS);
            BootstrapAttempt second = attempts.get(1).get(20, TimeUnit.SECONDS);

            assertNotEquals(first.backendPid(), second.backendPid(),
                    "Concurrent callers must use separate PostgreSQL sessions.");
            assertEquals(1, List.of(first, second).stream()
                    .filter(BootstrapAttempt::succeeded).count());
            assertEquals(1, List.of(first, second).stream()
                    .filter(attempt -> !attempt.succeeded()).count());
            BootstrapAttempt rejected = first.succeeded() ? second : first;
            assertEquals(IllegalStateException.class, rejected.failureType());
            assertEquals(
                    KullaniciRol.SISTEM_YONETICISI,
                    kullaniciRepository.findById(user.getId())
                            .orElseThrow().getRol());
            assertTrue(stateRepository.findById(1L).orElseThrow().isConsumed());
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    @Test
    void invalidSignatureLeavesRoleAndBootstrapStateUnchanged() {
        bootstrapService.createChallenge(credentials.getAddress());

        assertThrows(IllegalArgumentException.class,
                () -> bootstrapService.completeBootstrap(
                        credentials.getAddress(),
                        "0x" + "00".repeat(65)));

        assertEquals(
                KullaniciRol.BAGISCI,
                kullaniciRepository.findById(user.getId())
                        .orElseThrow().getRol());
        AdminBootstrapState persisted =
                stateRepository.findById(1L).orElseThrow();
        assertFalse(persisted.isConsumed());
        assertNotNull(persisted.getNonce());
    }

    @Test
    void outerTransactionRollbackRevertsRoleAndConsumedState() {
        AdminBootstrapService.Challenge challenge =
                bootstrapService.createChallenge(credentials.getAddress());
        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        assertThrows(RollbackMarker.class, () ->
                transactionTemplate.execute(status -> {
                    bootstrapService.completeBootstrap(
                            credentials.getAddress(),
                            sign(challenge.message()));
                    throw new RollbackMarker();
                }));

        assertEquals(
                KullaniciRol.BAGISCI,
                kullaniciRepository.findById(user.getId())
                        .orElseThrow().getRol());
        AdminBootstrapState persisted =
                stateRepository.findById(1L).orElseThrow();
        assertFalse(persisted.isConsumed());
        assertEquals(credentials.getAddress(),
                persisted.getHedefCuzdanAdresi());
        assertNotNull(persisted.getNonce());
    }

    private void resetBootstrapStateForTest() {
        state.setConsumed(false);
        state.setHedefCuzdanAdresi(null);
        state.setNonce(null);
        state.setChallengeOlusturulmaTarihi(null);
        state.setChallengeSonaErmeTarihi(null);
        stateRepository.saveAndFlush(state);
    }

    private void assertPostgresTestDatabase() throws Exception {
        String productName;
        try (var connection = jdbcTemplate.getDataSource().getConnection()) {
            productName = connection.getMetaData().getDatabaseProductName();
        }
        String currentDatabase = jdbcTemplate.queryForObject(
                "SELECT current_database()", String.class);
        assertEquals("PostgreSQL", productName);
        assertEquals(TEST_DATABASE_NAME, currentDatabase);
    }

    private String sign(String message) {
        Sign.SignatureData signature = Sign.signPrefixedMessage(
                message.getBytes(StandardCharsets.UTF_8),
                credentials.getEcKeyPair()
        );
        return Numeric.toHexString(signature.getR())
                + Numeric.toHexString(signature.getS()).substring(2)
                + Numeric.toHexString(signature.getV()).substring(2);
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Timed out waiting for concurrent test start.");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Concurrent test was interrupted.", exception);
        }
    }

    private record AdminBootstrapStateSnapshot(
            boolean consumed,
            String targetWalletAddress,
            String nonce,
            LocalDateTime challengeCreatedAt,
            LocalDateTime challengeExpiresAt
    ) {
    }

    private record BootstrapAttempt(
            Integer backendPid,
            boolean succeeded,
            Class<? extends RuntimeException> failureType
    ) {
    }

    private static final class RollbackMarker extends RuntimeException {
    }
}
