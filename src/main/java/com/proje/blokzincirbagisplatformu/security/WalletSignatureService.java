
package com.proje.blokzincirbagisplatformu.security;

import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.web3j.crypto.Keys;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import java.nio.charset.StandardCharsets;
import java.security.SignatureException;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class WalletSignatureService {

    private final CuzdanRepository cuzdanRepository;

    private static final int NONCE_GECERLILIK_DAKIKASI = 5;

    public WalletSignatureService(CuzdanRepository cuzdanRepository) {
        this.cuzdanRepository = cuzdanRepository;
    }

    // Cüzdan için tek kullanımlık nonce üretir.
    @Transactional
    public String generateNonce(String walletAddress) {

        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCaseForUpdate(walletAddress)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Bu cüzdan sistemde kayıtlı değil."
                        )
                );

        if (cuzdan.getDurum() == CuzdanDurumu.IPTAL) {
            throw new IllegalStateException(
                    "İptal edilmiş cüzdan doğrulanamaz."
            );
        }

        Kullanici kullanici = cuzdan.getKullanici();
        if (kullanici != null
                && kullanici.getHesapDurumu() != null
                && kullanici.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new IllegalStateException(
                    "Hesabınız aktif değil."
            );
        }

        String nonce = "Blokzincir Bagis Platformu Giris Nonce: "
                + UUID.randomUUID();

        cuzdan.setNonce(nonce);
        cuzdan.setNonceOlusturmaTarihi(LocalDateTime.now());

        cuzdanRepository.save(cuzdan);

        return nonce;
    }

    // MetaMask imzasını kontrol eder ve cüzdanı doğrular.
    @Transactional
    public boolean verifySignature(
            String walletAddress,
            String signature,
            String originalMessage
    ) {

        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCaseForUpdate(walletAddress)
                .orElse(null);

        if (cuzdan == null || cuzdan.getDurum() == CuzdanDurumu.IPTAL
                || cuzdan.getNonce() == null
                || cuzdan.getNonceOlusturmaTarihi() == null
                || originalMessage == null
                || signature == null
                || signature.isBlank()
                || !cuzdan.getNonce().equals(originalMessage)) {
            return false;
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = cuzdan.getNonceOlusturmaTarihi()
                .plusMinutes(NONCE_GECERLILIK_DAKIKASI);
        if (cuzdan.getNonceOlusturmaTarihi().isAfter(now)
                || !now.isBefore(expiresAt)) {
            cuzdan.setNonce(null);
            cuzdan.setNonceOlusturmaTarihi(null);
            cuzdanRepository.save(cuzdan);
            return false;
        }

        final String recoveredAddress;
        try {
            var recoveredPublicKey = Sign.signedPrefixedMessageToKey(
                    originalMessage.getBytes(StandardCharsets.UTF_8),
                    parseSignature(signature)
            );
            recoveredAddress = "0x" + Keys.getAddress(recoveredPublicKey);
        } catch (IllegalArgumentException | SignatureException exception) {
            return false;
        }

        if (!recoveredAddress.equalsIgnoreCase(cuzdan.getCuzdanAdresi())) {
            return false;
        }

        cuzdan.setDurum(CuzdanDurumu.DOGRULANDI);
        cuzdan.setDogrulamaTarihi(now);
        cuzdan.setNonce(null);
        cuzdan.setNonceOlusturmaTarihi(null);
        cuzdanRepository.save(cuzdan);
        return true;
    }

    // MetaMask imzasını R, S ve V parçalarına ayırır.
    private Sign.SignatureData parseSignature(String signatureHex) {

        byte[] signatureBytes =
                Numeric.hexStringToByteArray(signatureHex);

        if (signatureBytes.length != 65) {
            throw new IllegalArgumentException(
                    "Geçersiz imza uzunluğu."
            );
        }

        byte v = signatureBytes[64];

        if (v == 0 || v == 1) {
            v += 27;
        }

        if (v != 27 && v != 28) {
            throw new IllegalArgumentException(
                    "Geçersiz imza doğrulama değeri."
            );
        }

        byte[] r = new byte[32];
        byte[] s = new byte[32];

        System.arraycopy(signatureBytes, 0, r, 0, 32);
        System.arraycopy(signatureBytes, 32, s, 0, 32);

        return new Sign.SignatureData(v, r, s);
    }
}
