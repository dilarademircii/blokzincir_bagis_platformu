
package com.proje.blokzincirbagisplatformu.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;

@Service
public class KanitBelgesiDosyaService {

    private static final long MAKSIMUM_BOYUT = 10 * 1024 * 1024;

    private static final Set<String> IZIN_VERILEN_UZANTILAR =
            Set.of("pdf", "jpg", "jpeg", "png");

    private final Path yuklemeDizini;

    public KanitBelgesiDosyaService(
            @Value("${app.dosya-yukleme.kanit-belgeleri-dizini}")
            String dizin
    ) {
        this.yuklemeDizini = Paths.get(dizin)
                .toAbsolutePath()
                .normalize();
    }

    public KaydedilenDosya dosyaKaydet(MultipartFile dosya) {

        if (dosya == null || dosya.isEmpty()) {
            throw new IllegalArgumentException("Dosya boş olamaz.");
        }

        if (dosya.getSize() > MAKSIMUM_BOYUT) {
            throw new IllegalArgumentException(
                    "Dosya boyutu en fazla 10 MB olabilir."
            );
        }

        String orijinalAd = dosya.getOriginalFilename();

        if (orijinalAd == null || orijinalAd.isBlank()) {
            throw new IllegalArgumentException("Dosya adı geçersiz.");
        }

        orijinalAd = orijinalAd.replace("\\", "/");
        orijinalAd = orijinalAd.substring(
                orijinalAd.lastIndexOf('/') + 1
        );

        String uzanti = uzantiGetir(orijinalAd);

        if (!IZIN_VERILEN_UZANTILAR.contains(uzanti)) {
            throw new IllegalArgumentException(
                    "Sadece PDF, JPG, JPEG ve PNG dosyaları yüklenebilir."
            );
        }

        try {
            byte[] icerik = dosya.getBytes();

            dosyaIceriginiDogrula(icerik, uzanti);

            String hash = sha256Hesapla(icerik);

            Files.createDirectories(yuklemeDizini);

            String yeniDosyaAdi = UUID.randomUUID() + "." + uzanti;

            Path hedef = yuklemeDizini.resolve(yeniDosyaAdi)
                    .normalize();

            if (!hedef.startsWith(yuklemeDizini)) {
                throw new IllegalArgumentException(
                        "Geçersiz dosya yolu."
                );
            }

            Files.write(
                    hedef,
                    icerik,
                    StandardOpenOption.CREATE_NEW
            );

            String dosyaYolu = yuklemeDizini
                    .relativize(hedef)
                    .toString();

            return new KaydedilenDosya(
                    orijinalAd,
                    dosyaYolu,
                    hash
            );

        } catch (IOException e) {
            throw new RuntimeException(
                    "Dosya sunucuya kaydedilemedi.", e
            );
        }
    }

    public void dosyaSil(String dosyaYolu) {

        if (dosyaYolu == null || dosyaYolu.isBlank()) {
            return;
        }

        try {
            Path hedef = yuklemeDizini
                    .resolve(dosyaYolu)
                    .normalize();

            if (!hedef.startsWith(yuklemeDizini)) {
                throw new IllegalArgumentException(
                        "Geçersiz dosya yolu."
                );
            }

            Files.deleteIfExists(hedef);

        } catch (IOException e) {
            throw new RuntimeException(
                    "Dosya silinemedi.", e
            );
        }
    }
    public byte[] dosyaOku(String dosyaYolu) {

        if (dosyaYolu == null || dosyaYolu.isBlank()) {
            throw new IllegalArgumentException(
                    "Dosya yolu bulunamadı."
            );
        }

        try {
            Path hedef = yuklemeDizini
                    .resolve(dosyaYolu)
                    .normalize();

            if (!hedef.startsWith(yuklemeDizini)) {
                throw new IllegalArgumentException(
                        "Geçersiz dosya yolu."
                );
            }

            if (!Files.exists(hedef) || !Files.isRegularFile(hedef)) {
                throw new IllegalArgumentException(
                        "Dosya sunucuda bulunamadı."
                );
            }

            return Files.readAllBytes(hedef);

        } catch (IOException e) {
            throw new RuntimeException(
                    "Dosya okunamadı.", e
            );
        }
    }

    public String mimeTypeGetir(String dosyaAdi) {

        String uzanti = uzantiGetir(dosyaAdi);

        return switch (uzanti) {
            case "pdf" -> "application/pdf";
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            default -> "application/octet-stream";
        };
    }
    private String uzantiGetir(String dosyaAdi) {

        int nokta = dosyaAdi.lastIndexOf('.');

        if (nokta < 0 || nokta == dosyaAdi.length() - 1) {
            throw new IllegalArgumentException(
                    "Dosya uzantısı bulunamadı."
            );
        }

        return dosyaAdi.substring(nokta + 1).toLowerCase();
    }

    private void dosyaIceriginiDogrula(
            byte[] icerik,
            String uzanti
    ) {

        boolean gecerli = switch (uzanti) {
            case "pdf" ->
                    icerik.length >= 5
                            && icerik[0] == '%'
                            && icerik[1] == 'P'
                            && icerik[2] == 'D'
                            && icerik[3] == 'F'
                            && icerik[4] == '-';

            case "jpg", "jpeg" ->
                    icerik.length >= 3
                            && (icerik[0] & 0xFF) == 0xFF
                            && (icerik[1] & 0xFF) == 0xD8
                            && (icerik[2] & 0xFF) == 0xFF;

            case "png" ->
                    icerik.length >= 8
                            && (icerik[0] & 0xFF) == 0x89
                            && icerik[1] == 'P'
                            && icerik[2] == 'N'
                            && icerik[3] == 'G'
                            && (icerik[4] & 0xFF) == 0x0D
                            && (icerik[5] & 0xFF) == 0x0A
                            && (icerik[6] & 0xFF) == 0x1A
                            && (icerik[7] & 0xFF) == 0x0A;

            default -> false;
        };

        if (!gecerli) {
            throw new IllegalArgumentException(
                    "Dosya içeriği seçilen dosya uzantısıyla uyuşmuyor."
            );
        }
    }

    private String sha256Hesapla(byte[] icerik) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(icerik);

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(
                    "SHA-256 algoritması kullanılamıyor.", e
            );
        }
    }

    public record KaydedilenDosya(
            String dosyaAdi,
            String dosyaYolu,
            String dosyaHash
    ) {}
}
