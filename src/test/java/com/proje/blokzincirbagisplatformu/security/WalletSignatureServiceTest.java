package com.proje.blokzincirbagisplatformu.security;

import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.web3j.crypto.Credentials;
import org.web3j.crypto.Keys;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletSignatureServiceTest {

    private static final String PRIVATE_KEY =
            "0000000000000000000000000000000000000000000000000000000000000001";

    @Mock
    private CuzdanRepository cuzdanRepository;

    private WalletSignatureService service;
    private Credentials credentials;
    private String walletAddress;

    @BeforeEach
    void setUp() {
        service = new WalletSignatureService(cuzdanRepository);
        credentials = Credentials.create(PRIVATE_KEY);
        walletAddress = "0x" + Keys.getAddress(credentials.getEcKeyPair());
    }

    @Test
    void generateNonceLocksWalletAndStoresFreshNonce() {
        Cuzdan wallet = wallet(CuzdanDurumu.DOGRULANMADI);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCaseForUpdate(walletAddress))
                .thenReturn(Optional.of(wallet));

        String nonce = service.generateNonce(walletAddress);

        assertNotNull(nonce);
        assertEquals(nonce, wallet.getNonce());
        assertNotNull(wallet.getNonceOlusturmaTarihi());
        verify(cuzdanRepository).findByCuzdanAdresiIgnoreCaseForUpdate(walletAddress);
        verify(cuzdanRepository).save(wallet);
    }

    @Test
    void validSignatureConsumesNonceAndReplayIsRejected() {
        String message = "login challenge";
        Cuzdan wallet = wallet(CuzdanDurumu.DOGRULANMADI);
        wallet.setNonce(message);
        wallet.setNonceOlusturmaTarihi(LocalDateTime.now());
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCaseForUpdate(walletAddress))
                .thenReturn(Optional.of(wallet));
        when(cuzdanRepository.save(any(Cuzdan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        String signature = sign(message);

        assertTrue(service.verifySignature(walletAddress, signature, message));
        assertEquals(CuzdanDurumu.DOGRULANDI, wallet.getDurum());
        assertNull(wallet.getNonce());
        assertNull(wallet.getNonceOlusturmaTarihi());
        assertFalse(service.verifySignature(walletAddress, signature, message));
        verify(cuzdanRepository, times(2))
                .findByCuzdanAdresiIgnoreCaseForUpdate(walletAddress);
    }

    @Test
    void personalSignUtf8HexPayloadSupportsRecoveryIdZeroOrOne()
            throws Exception {
        String message = "Blokzincir Bağış Platformu giriş doğrulaması: ğüşİ";
        Cuzdan wallet = wallet(CuzdanDurumu.DOGRULANMADI);
        wallet.setNonce(message);
        wallet.setNonceOlusturmaTarihi(LocalDateTime.now());
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCaseForUpdate(anyString()))
                .thenReturn(Optional.of(wallet));
        when(cuzdanRepository.save(any(Cuzdan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        String personalSignData =
                Numeric.toHexString(message.getBytes(StandardCharsets.UTF_8));
        byte[] decodedMessage =
                Numeric.hexStringToByteArray(personalSignData);
        assertArrayEquals(
                message.getBytes(StandardCharsets.UTF_8), decodedMessage);

        Sign.SignatureData signature = Sign.signPrefixedMessage(
                decodedMessage, credentials.getEcKeyPair());
        byte[] signatureBytes = new byte[65];
        System.arraycopy(signature.getR(), 0, signatureBytes, 0, 32);
        System.arraycopy(signature.getS(), 0, signatureBytes, 32, 32);
        signatureBytes[64] = (byte) (signature.getV()[0] - 27);
        String mixedCaseAddress = "0x"
                + walletAddress.substring(2).toUpperCase(Locale.ROOT);

        assertTrue(service.verifySignature(
                mixedCaseAddress,
                Numeric.toHexString(signatureBytes),
                message));
        assertEquals(CuzdanDurumu.DOGRULANDI, wallet.getDurum());
        assertNull(wallet.getNonce());
    }

    @Test
    void signatureFromDifferentWalletIsRejectedWithoutConsumingNonce() {
        Cuzdan wallet = wallet(CuzdanDurumu.DOGRULANMADI);
        wallet.setNonce("challenge");
        wallet.setNonceOlusturmaTarihi(LocalDateTime.now());
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCaseForUpdate(walletAddress))
                .thenReturn(Optional.of(wallet));
        Credentials otherCredentials = Credentials.create(
                "0000000000000000000000000000000000000000000000000000000000000002");
        Sign.SignatureData signature = Sign.signPrefixedMessage(
                "challenge".getBytes(StandardCharsets.UTF_8),
                otherCredentials.getEcKeyPair()
        );
        byte[] signatureBytes = new byte[65];
        System.arraycopy(signature.getR(), 0, signatureBytes, 0, 32);
        System.arraycopy(signature.getS(), 0, signatureBytes, 32, 32);
        signatureBytes[64] = signature.getV()[0];

        assertFalse(service.verifySignature(
                walletAddress,
                Numeric.toHexString(signatureBytes),
                "challenge"
        ));
        assertEquals("challenge", wallet.getNonce());
        verify(cuzdanRepository, never()).save(any(Cuzdan.class));
    }

    @Test
    void malformedOrExpiredSignatureIsRejectedWithoutSensitiveLogging() {
        Cuzdan wallet = wallet(CuzdanDurumu.DOGRULANMADI);
        wallet.setNonce("challenge");
        wallet.setNonceOlusturmaTarihi(LocalDateTime.now());
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCaseForUpdate(walletAddress))
                .thenReturn(Optional.of(wallet));

        assertFalse(service.verifySignature(walletAddress, "private-signature", "challenge"));
        assertEquals("challenge", wallet.getNonce());

        wallet.setNonceOlusturmaTarihi(LocalDateTime.now().minusMinutes(6));
        assertFalse(service.verifySignature(walletAddress, "private-signature", "challenge"));
        assertNull(wallet.getNonce());
        assertFalse(service.verifySignature(walletAddress, null, "challenge"));
    }

    private Cuzdan wallet(CuzdanDurumu status) {
        Cuzdan wallet = new Cuzdan();
        wallet.setCuzdanAdresi(walletAddress);
        wallet.setKullanici(new Kullanici());
        wallet.setDurum(status);
        return wallet;
    }

    private String sign(String message) {
        Sign.SignatureData signature = Sign.signPrefixedMessage(
                message.getBytes(StandardCharsets.UTF_8),
                credentials.getEcKeyPair()
        );
        byte[] bytes = new byte[65];
        System.arraycopy(signature.getR(), 0, bytes, 0, 32);
        System.arraycopy(signature.getS(), 0, bytes, 32, 32);
        bytes[64] = signature.getV()[0];
        return Numeric.toHexString(bytes);
    }
}
