
package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.service.JwtService;
import com.proje.blokzincirbagisplatformu.security.WalletSignatureService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth/wallet")
public class AuthController {

    private final WalletSignatureService walletSignatureService;
    private final JwtService jwtService;
    private final CuzdanRepository cuzdanRepository;

    public AuthController(
            WalletSignatureService walletSignatureService,
            JwtService jwtService,
            CuzdanRepository cuzdanRepository
    ) {
        this.walletSignatureService = walletSignatureService;
        this.jwtService = jwtService;
        this.cuzdanRepository = cuzdanRepository;
    }

    // Cüzdan nonce isteği
    public record WalletNonceRequest(
            @NotBlank String walletAddress
    ) {}

    // Cüzdan imza doğrulama isteği
    public record WalletVerifyRequest(
            @NotBlank String walletAddress,
            @NotBlank String signature,
            @NotBlank String message
    ) {}

    // 1. Adım: Cüzdan için nonce üretir.
    @PostMapping("/nonce")
    public ResponseEntity<Map<String, String>> getNonce(
            @Valid @RequestBody WalletNonceRequest request
    ) {
        try {
            String nonceMessage =
                    walletSignatureService.generateNonce(
                            request.walletAddress()
                    );

            return ResponseEntity.ok(
                    Map.of("message", nonceMessage)
            );

        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    // 2. Adım: MetaMask imzasını doğrular ve JWT üretir.
    @PostMapping("/verify")
    public ResponseEntity<Map<String, String>> verifySignature(
            @Valid @RequestBody WalletVerifyRequest request
    ) {

        Optional<Cuzdan> cuzdanOptional =
                cuzdanRepository.findByCuzdanAdresiIgnoreCase(
                        request.walletAddress()
                );

        if (cuzdanOptional.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Cüzdan kayıtlı değil."));
        }

        Cuzdan cuzdan = cuzdanOptional.get();

        if (cuzdan.getDurum() == CuzdanDurumu.IPTAL) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Cüzdanınız iptal edilmiş."));
        }

        if (cuzdan.getKullanici() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "error",
                            "Cüzdan bir kullanıcıya bağlı değil."
                    ));
        }

        Kullanici kullanici = cuzdan.getKullanici();

        if (kullanici.getHesapDurumu() != HesapDurumu.AKTIF) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Hesabınız aktif değil."));
        }

        if (kullanici.getRol() == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of(
                            "error",
                            "Kullanıcı rolü tanımlanmamış."
                    ));
        }

        boolean isValid = walletSignatureService.verifySignature(
                request.walletAddress(),
                request.signature(),
                request.message()
        );

        if (!isValid) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "error",
                            "Geçersiz veya süresi dolmuş cüzdan imzası."
                    ));
        }

        // İmza doğrulamasından sonra cüzdanı tekrar getir.
        Cuzdan guncelCuzdan =
                cuzdanRepository.findByCuzdanAdresiIgnoreCase(
                        request.walletAddress()
                ).orElse(null);

        if (guncelCuzdan == null ||
                guncelCuzdan.getDurum() != CuzdanDurumu.DOGRULANDI) {

            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of(
                            "error",
                            "Cüzdan doğrulanamadı."
                    ));
        }

        // Güncel kullanıcı bilgilerini kontrol et.
        Kullanici guncelKullanici = guncelCuzdan.getKullanici();

        if (guncelKullanici == null ||
                guncelKullanici.getHesapDurumu() != HesapDurumu.AKTIF) {

            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of(
                            "error",
                            "Kullanıcı hesabı aktif değil."
                    ));
        }

        if (guncelKullanici.getRol() == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of(
                            "error",
                            "Kullanıcı rolü tanımlanmamış."
                    ));
        }

        // Kullanıcının gerçek rolüyle JWT oluştur.
        String token = jwtService.generateToken(
                guncelCuzdan.getCuzdanAdresi(),
                guncelKullanici.getRol()
        );

        return ResponseEntity.ok(
                Map.of(
                        "token", token,
                        "walletAddress", guncelCuzdan.getCuzdanAdresi(),
                        "message", "Cüzdan doğrulaması başarılı."
                )
        );
    }
}
