package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.model.AdminBootstrapState;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.AdminBootstrapStateRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.web3j.crypto.Credentials;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapServiceTest {

    private static final String PRIVATE_KEY =
            "1";
    private static final String OTHER_PRIVATE_KEY =
            "2";
    private static final Credentials CREDENTIALS =
            Credentials.create(PRIVATE_KEY);
    private static final Credentials OTHER_CREDENTIALS =
            Credentials.create(OTHER_PRIVATE_KEY);
    private static final String WALLET_ADDRESS =
            CREDENTIALS.getAddress();
    private static final String OTHER_WALLET_ADDRESS =
            OTHER_CREDENTIALS.getAddress();

    @Mock
    private AdminBootstrapStateRepository stateRepository;

    @Mock
    private CuzdanRepository cuzdanRepository;

    private AdminBootstrapService service;
    private AdminBootstrapState state;
    private Cuzdan wallet;
    private Kullanici user;

    @BeforeEach
    void setUp() {
        service = new AdminBootstrapService(stateRepository, cuzdanRepository);
        state = new AdminBootstrapState();
        state.setId(1L);
        when(stateRepository.findSingletonForUpdate())
                .thenReturn(Optional.of(state));

        user = new Kullanici();
        user.setRol(KullaniciRol.BAGISCI);
        user.setHesapDurumu(HesapDurumu.AKTIF);

        wallet = new Cuzdan();
        wallet.setCuzdanAdresi(WALLET_ADDRESS);
        wallet.setDurum(CuzdanDurumu.DOGRULANDI);
        wallet.setKullanici(user);
    }

    @Test
    void createsChallengeWithoutChangingWalletLoginNonce() {
        wallet.setNonce("login-nonce");
        wallet.setNonceOlusturmaTarihi(LocalDateTime.now());
        when(cuzdanRepository.findVerifiedActiveByAddressForUpdate(
                WALLET_ADDRESS)).thenReturn(Optional.of(wallet));

        AdminBootstrapService.Challenge challenge =
                service.createChallenge(WALLET_ADDRESS);

        assertTrue(challenge.message().contains(
                "Blokzincir Bagis Platformu"));
        assertTrue(challenge.message().contains("Amac: ADMIN_BOOTSTRAP"));
        assertTrue(challenge.message().contains(WALLET_ADDRESS));
        assertTrue(challenge.expiresAt().isAfter(LocalDateTime.now()));
        assertEquals("login-nonce", wallet.getNonce());
        assertEquals(WALLET_ADDRESS, state.getHedefCuzdanAdresi());
        assertEquals(64, state.getNonce().length());
        assertNotEquals("login-nonce", state.getNonce());
        assertEquals(challenge.expiresAt(),
                state.getChallengeSonaErmeTarihi());
    }

    @Test
    void completesBootstrapWithValidWalletSignature() throws Exception {
        createPendingChallenge();
        when(cuzdanRepository.findVerifiedActiveByAddressForUpdate(
                WALLET_ADDRESS)).thenReturn(Optional.of(wallet));
        String signature = sign(challengeMessage());

        service.completeBootstrap(WALLET_ADDRESS, signature);

        assertEquals(KullaniciRol.SISTEM_YONETICISI, user.getRol());
        assertTrue(state.isConsumed());
        assertEquals(WALLET_ADDRESS, state.getHedefCuzdanAdresi());
        assertNull(state.getNonce());
        assertNull(state.getChallengeOlusturulmaTarihi());
        assertNull(state.getChallengeSonaErmeTarihi());
    }

    @Test
    void rejectsMalformedOrIncorrectSignatureWithoutChangingState() {
        createPendingChallenge();
        when(cuzdanRepository.findVerifiedActiveByAddressForUpdate(
                WALLET_ADDRESS)).thenReturn(Optional.of(wallet));

        assertThrows(IllegalArgumentException.class,
                () -> service.completeBootstrap(WALLET_ADDRESS, "invalid"));

        assertEquals(KullaniciRol.BAGISCI, user.getRol());
        assertFalse(state.isConsumed());
    }

    @Test
    void rejectsSignatureFromDifferentWallet() throws Exception {
        createPendingChallenge();
        when(cuzdanRepository.findVerifiedActiveByAddressForUpdate(
                WALLET_ADDRESS)).thenReturn(Optional.of(wallet));
        String signature = sign(OTHER_CREDENTIALS, challengeMessage());

        assertThrows(IllegalArgumentException.class,
                () -> service.completeBootstrap(WALLET_ADDRESS, signature));

        assertEquals(KullaniciRol.BAGISCI, user.getRol());
        assertFalse(state.isConsumed());
    }

    @Test
    void rejectsExpiredChallenge() {
        createPendingChallenge();
        state.setChallengeSonaErmeTarihi(LocalDateTime.now().minusSeconds(1));

        assertThrows(IllegalStateException.class,
                () -> service.completeBootstrap(WALLET_ADDRESS, "signature"));

        assertEquals(KullaniciRol.BAGISCI, user.getRol());
        assertFalse(state.isConsumed());
    }

    @Test
    void rejectsInactiveUserDuringChallengeCreation() {
        user.setHesapDurumu(HesapDurumu.PASIF);
        when(cuzdanRepository.findVerifiedActiveByAddressForUpdate(
                WALLET_ADDRESS)).thenReturn(Optional.of(wallet));

        assertThrows(IllegalArgumentException.class,
                () -> service.createChallenge(WALLET_ADDRESS));
    }

    @Test
    void rejectsUnverifiedWalletDuringChallengeCreation() {
        wallet.setDurum(CuzdanDurumu.DOGRULANMADI);
        when(cuzdanRepository.findVerifiedActiveByAddressForUpdate(
                WALLET_ADDRESS)).thenReturn(Optional.of(wallet));

        assertThrows(IllegalArgumentException.class,
                () -> service.createChallenge(WALLET_ADDRESS));
    }

    @Test
    void rejectsAlreadyConsumedBootstrapBeforeCreatingChallenge() {
        state.setConsumed(true);

        assertThrows(IllegalStateException.class,
                () -> service.createChallenge(WALLET_ADDRESS));
    }

    @Test
    void rejectsRetryAfterSuccessfulBootstrap() throws Exception {
        createPendingChallenge();
        when(cuzdanRepository.findVerifiedActiveByAddressForUpdate(
                WALLET_ADDRESS)).thenReturn(Optional.of(wallet));
        service.completeBootstrap(WALLET_ADDRESS, sign(challengeMessage()));

        assertThrows(IllegalStateException.class,
                () -> service.completeBootstrap(
                        WALLET_ADDRESS, sign(challengeMessage())));
        verify(stateRepository,
                org.mockito.Mockito.times(2)).findSingletonForUpdate();
    }

    @Test
    void rejectsDifferentAddressFromChallengeTarget() {
        createPendingChallenge();

        assertThrows(IllegalStateException.class,
                () -> service.completeBootstrap(
                        OTHER_WALLET_ADDRESS, "signature"));

        assertEquals(KullaniciRol.BAGISCI, user.getRol());
        assertFalse(state.isConsumed());
    }

    private void createPendingChallenge() {
        LocalDateTime now = LocalDateTime.now();
        state.setHedefCuzdanAdresi(WALLET_ADDRESS);
        state.setNonce("a".repeat(64));
        state.setChallengeOlusturulmaTarihi(now.minusSeconds(1));
        state.setChallengeSonaErmeTarihi(now.plusMinutes(5));
    }

    private String challengeMessage() {
        return "Blokzincir Bagis Platformu\n"
                + "Amac: ADMIN_BOOTSTRAP\n"
                + "Cuzdan: " + WALLET_ADDRESS + "\n"
                + "Nonce: " + state.getNonce();
    }

    private static String sign(String message) throws Exception {
        return sign(CREDENTIALS, message);
    }

    private static String sign(Credentials credentials, String message)
            throws Exception {
        Sign.SignatureData signature = Sign.signPrefixedMessage(
                message.getBytes(StandardCharsets.UTF_8),
                credentials.getEcKeyPair()
        );
        return Numeric.toHexString(signature.getR())
                + Numeric.toHexString(signature.getS()).substring(2)
                + Numeric.toHexString(signature.getV()).substring(2);
    }
}
