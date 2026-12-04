package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.model.AdminBootstrapState;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.AdminBootstrapStateRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.web3j.crypto.Keys;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.SignatureException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Objects;
import java.util.regex.Pattern;

@Service
public class AdminBootstrapService {

    private static final long BOOTSTRAP_STATE_ID = 1L;
    private static final int NONCE_BYTE_COUNT = 32;
    private static final int CHALLENGE_VALIDITY_MINUTES = 5;
    private static final Pattern WALLET_ADDRESS_PATTERN =
            Pattern.compile("^0x[0-9a-fA-F]{40}$");
    private static final Pattern SIGNATURE_PATTERN =
            Pattern.compile("^(0x)?[0-9a-fA-F]{130}$");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String MESSAGE_PREFIX =
            "Blokzincir Bagis Platformu\n"
                    + "Amac: ADMIN_BOOTSTRAP\n"
                    + "Cuzdan: ";

    private final AdminBootstrapStateRepository stateRepository;
    private final CuzdanRepository cuzdanRepository;

    public AdminBootstrapService(
            AdminBootstrapStateRepository stateRepository,
            CuzdanRepository cuzdanRepository
    ) {
        this.stateRepository = stateRepository;
        this.cuzdanRepository = cuzdanRepository;
    }

    @Transactional
    public Challenge createChallenge(String targetWalletAddress) {
        String validatedAddress = validateWalletAddress(targetWalletAddress);
        AdminBootstrapState state = lockBootstrapState();
        ensureNotConsumed(state);

        Cuzdan cuzdan = findEligibleWallet(validatedAddress);
        String canonicalAddress = cuzdan.getCuzdanAdresi();
        String nonce = createNonce();
        LocalDateTime createdAt = LocalDateTime.now();
        LocalDateTime expiresAt =
                createdAt.plusMinutes(CHALLENGE_VALIDITY_MINUTES);

        state.setHedefCuzdanAdresi(canonicalAddress);
        state.setNonce(nonce);
        state.setChallengeOlusturulmaTarihi(createdAt);
        state.setChallengeSonaErmeTarihi(expiresAt);

        return new Challenge(
                createMessage(canonicalAddress, nonce),
                expiresAt
        );
    }

    @Transactional
    public void completeBootstrap(
            String targetWalletAddress,
            String signature
    ) {
        String validatedAddress = validateWalletAddress(targetWalletAddress);
        AdminBootstrapState state = lockBootstrapState();
        ensureNotConsumed(state);

        LocalDateTime createdAt = state.getChallengeOlusturulmaTarihi();
        LocalDateTime expiresAt = state.getChallengeSonaErmeTarihi();
        String storedAddress = state.getHedefCuzdanAdresi();
        String nonce = state.getNonce();
        if (createdAt == null || expiresAt == null
                || storedAddress == null || nonce == null
                || !storedAddress.equalsIgnoreCase(validatedAddress)) {
            throw new IllegalStateException(
                    "Bootstrap challenge is missing or does not match.");
        }

        LocalDateTime now = LocalDateTime.now();
        if (createdAt.isAfter(now) || !now.isBefore(expiresAt)
                || !expiresAt.isAfter(createdAt)) {
            throw new IllegalStateException(
                    "Bootstrap challenge is expired or invalid.");
        }

        Cuzdan cuzdan = findEligibleWallet(storedAddress);
        String challengeMessage = createMessage(storedAddress, nonce);
        String recoveredAddress = recoverSigner(challengeMessage, signature);
        if (!storedAddress.equalsIgnoreCase(recoveredAddress)
                || !cuzdan.getCuzdanAdresi()
                .equalsIgnoreCase(recoveredAddress)) {
            throw new IllegalArgumentException(
                    "Wallet signature does not match the challenge.");
        }

        Kullanici user = cuzdan.getKullanici();
        user.setRol(KullaniciRol.SISTEM_YONETICISI);
        state.setConsumed(true);
        state.setNonce(null);
        state.setChallengeOlusturulmaTarihi(null);
        state.setChallengeSonaErmeTarihi(null);
    }

    private AdminBootstrapState lockBootstrapState() {
        return stateRepository.findSingletonForUpdate()
                .filter(state -> Objects.equals(
                        state.getId(), BOOTSTRAP_STATE_ID))
                .orElseThrow(() -> new EntityNotFoundException(
                        "Admin bootstrap state is not initialized."));
    }

    private static void ensureNotConsumed(AdminBootstrapState state) {
        if (state.isConsumed()) {
            throw new IllegalStateException(
                    "Admin bootstrap has already been consumed.");
        }
    }

    private Cuzdan findEligibleWallet(String walletAddress) {
        Cuzdan cuzdan = cuzdanRepository
                .findVerifiedActiveByAddressForUpdate(walletAddress)
                .orElseThrow(() -> new IllegalArgumentException(
                        "An active user with a verified wallet was not found."));
        Kullanici user = cuzdan.getKullanici();
        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI
                || user == null
                || user.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new IllegalArgumentException(
                    "An active user with a verified wallet was not found.");
        }
        return cuzdan;
    }

    private static String validateWalletAddress(String walletAddress) {
        if (walletAddress == null
                || !WALLET_ADDRESS_PATTERN.matcher(walletAddress).matches()) {
            throw new IllegalArgumentException(
                    "A valid wallet address is required.");
        }
        return walletAddress;
    }

    private static String createNonce() {
        byte[] nonce = new byte[NONCE_BYTE_COUNT];
        SECURE_RANDOM.nextBytes(nonce);
        return HexFormat.of().formatHex(nonce);
    }

    private static String createMessage(String walletAddress, String nonce) {
        return MESSAGE_PREFIX + walletAddress + "\nNonce: " + nonce;
    }

    private static String recoverSigner(String message, String signature) {
        if (signature == null
                || !SIGNATURE_PATTERN.matcher(signature).matches()) {
            throw new IllegalArgumentException("Wallet signature is invalid.");
        }

        byte[] signatureBytes = Numeric.hexStringToByteArray(signature);
        byte v = signatureBytes[64];
        if (v == 0 || v == 1) {
            v += 27;
        }
        if (v != 27 && v != 28) {
            throw new IllegalArgumentException("Wallet signature is invalid.");
        }

        byte[] r = new byte[32];
        byte[] s = new byte[32];
        System.arraycopy(signatureBytes, 0, r, 0, r.length);
        System.arraycopy(signatureBytes, 32, s, 0, s.length);

        try {
            var publicKey = Sign.signedPrefixedMessageToKey(
                    message.getBytes(StandardCharsets.UTF_8),
                    new Sign.SignatureData(v, r, s)
            );
            return "0x" + Keys.getAddress(publicKey);
        } catch (SignatureException exception) {
            throw new IllegalArgumentException(
                    "Wallet signature is invalid."
            );
        }
    }

    public record Challenge(String message, LocalDateTime expiresAt) {
    }
}
