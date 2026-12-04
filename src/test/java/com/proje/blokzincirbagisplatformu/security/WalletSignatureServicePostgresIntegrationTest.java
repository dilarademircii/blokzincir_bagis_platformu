package com.proje.blokzincirbagisplatformu.security;

import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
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

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class WalletSignatureServicePostgresIntegrationTest {

    private static final String TEST_DATABASE_NAME =
            "blokzincir_bagis_test_db";
    private static final Pattern POSTGRES_JDBC_URL = Pattern.compile(
            "^jdbc:postgresql://[^/]+/([^?]+)(?:\\?.*)?$");

    @Autowired
    private WalletSignatureService walletSignatureService;

    @Autowired
    private CuzdanRepository cuzdanRepository;

    @Autowired
    private KullaniciRepository kullaniciRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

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

        Matcher matcher = POSTGRES_JDBC_URL.matcher(
                System.getenv("TEST_DB_URL"));
        if (!matcher.matches()
                || !TEST_DATABASE_NAME.equals(matcher.group(1))) {
            throw new IllegalStateException(
                    "TEST_DB_URL must point to the dedicated test database.");
        }
    }

    @BeforeEach
    void setUp() {
        String databaseName = jdbcTemplate.queryForObject(
                "SELECT current_database()", String.class);
        assertEquals(TEST_DATABASE_NAME, databaseName);
        assertTrue(jdbcTemplate.queryForObject(
                "SELECT version()", String.class).startsWith("PostgreSQL"));

        credentials = Credentials.create(
                "0000000000000000000000000000000000000000000000000000000000000001");
        user = new Kullanici();
        user.setAd("Wallet auth integration");
        user.setSoyad("Test");
        user.setEmail("wallet-auth-" + UUID.randomUUID() + "@example.test");
        user.setSifreHash("integration-test-hash");
        user.setRol(KullaniciRol.BAGISCI);
        user.setHesapDurumu(HesapDurumu.AKTIF);
        user = kullaniciRepository.saveAndFlush(user);

        wallet = new Cuzdan();
        wallet.setCuzdanAdresi(credentials.getAddress());
        wallet.setDurum(CuzdanDurumu.DOGRULANMADI);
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
    }

    @Test
    void concurrentVerificationConsumesOneNonceExactlyOnce() throws Exception {
        String message = "login:" + UUID.randomUUID();
        wallet.setNonce(message);
        wallet.setNonceOlusturmaTarihi(LocalDateTime.now());
        wallet = cuzdanRepository.saveAndFlush(wallet);
        String signature = sign(message);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        TransactionTemplate transactions =
                new TransactionTemplate(transactionManager);

        try {
            List<Future<Attempt>> attempts = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                attempts.add(executor.submit(() -> transactions.execute(status -> {
                    Integer backendPid = jdbcTemplate.queryForObject(
                            "SELECT pg_backend_pid()", Integer.class);
                    ready.countDown();
                    await(start);
                    boolean accepted = walletSignatureService.verifySignature(
                            credentials.getAddress(), signature, message);
                    return new Attempt(backendPid, accepted);
                })));
            }

            assertTrue(ready.await(10, TimeUnit.SECONDS),
                    "Both database transactions should be ready.");
            start.countDown();

            Attempt first = attempts.get(0).get(20, TimeUnit.SECONDS);
            Attempt second = attempts.get(1).get(20, TimeUnit.SECONDS);
            assertNotEquals(first.backendPid(), second.backendPid(),
                    "Each attempt must use a separate PostgreSQL session.");
            assertNotEquals(first.accepted(), second.accepted(),
                    "Exactly one request may consume the nonce.");
        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        Cuzdan persisted = cuzdanRepository.findById(wallet.getId()).orElseThrow();
        assertEquals(CuzdanDurumu.DOGRULANDI, persisted.getDurum());
        assertNull(persisted.getNonce());
        assertNull(persisted.getNonceOlusturmaTarihi());
    }

    private String sign(String message) {
        Sign.SignatureData signature = Sign.signPrefixedMessage(
                message.getBytes(StandardCharsets.UTF_8),
                credentials.getEcKeyPair());
        byte[] bytes = new byte[65];
        System.arraycopy(signature.getR(), 0, bytes, 0, 32);
        System.arraycopy(signature.getS(), 0, bytes, 32, 32);
        bytes[64] = signature.getV()[0];
        return Numeric.toHexString(bytes);
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Timed out waiting to start concurrent verification.");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Concurrent verification was interrupted.");
        }
    }

    private record Attempt(int backendPid, boolean accepted) {
    }
}
