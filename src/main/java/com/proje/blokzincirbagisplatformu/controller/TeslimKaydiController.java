package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.TeslimKaydi;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.model.enums.TeslimDurumu;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KampanyaRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import com.proje.blokzincirbagisplatformu.repository.TeslimKaydiRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

@RestController
@RequestMapping("/api/teslimler")
public class TeslimKaydiController {

    private final TeslimKaydiRepository teslimKaydiRepository;
    private final KampanyaRepository kampanyaRepository;
    private final CuzdanRepository cuzdanRepository;
    private final KullaniciRepository kullaniciRepository;

    public TeslimKaydiController(
            TeslimKaydiRepository teslimKaydiRepository,
            KampanyaRepository kampanyaRepository,
            CuzdanRepository cuzdanRepository,
            KullaniciRepository kullaniciRepository
    ) {
        this.teslimKaydiRepository = teslimKaydiRepository;
        this.kampanyaRepository = kampanyaRepository;
        this.cuzdanRepository = cuzdanRepository;
        this.kullaniciRepository = kullaniciRepository;
    }

    public record TeslimOlusturRequest(
            @NotNull Long kampanyaId,
            @NotNull TeslimDurumu durum,
            @NotBlank String aciklama,
            LocalDateTime teslimTarihi,
            String kanitDosyaAdi,
            String kanitOzeti
    ) {}

    public record TeslimResponse(
            Long id,
            Long kampanyaId,
            TeslimDurumu durum,
            String aciklama,
            LocalDateTime teslimTarihi,
            String kanitDosyaAdi,
            String kanitHash,
            String transactionHash,
            LocalDateTime olusturmaTarihi
    ) {}

    @PostMapping
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI')")
    public ResponseEntity<TeslimResponse> teslimOlustur(
            @Valid @RequestBody TeslimOlusturRequest request,
            @AuthenticationPrincipal String principal
    ) {
        Kullanici kullanici = cuzdanRepository.findByCuzdanAdresiIgnoreCase(principal)
                .map(Cuzdan::getKullanici)
                .orElseGet(() -> kullaniciRepository.findByEmailIgnoreCase(principal)
                        .orElseThrow(() -> new AccessDeniedException("Kullanıcı bulunamadı.")));

        Kampanya kampanya = kampanyaRepository.findById(request.kampanyaId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Kampanya bulunamadı."));

        if (kullanici.getRol() == KullaniciRol.KURUM_YONETICISI) {
            if (kullanici.getKurum() == null || kampanya.getKurum() == null
                    || !kullanici.getKurum().getId().equals(kampanya.getKurum().getId())) {
                throw new AccessDeniedException("Yalnızca kendi kurumunuza ait kampanyalar için teslim kaydı oluşturabilirsiniz.");
            }
        }

        TeslimKaydi kayit = new TeslimKaydi();
        kayit.setKampanya(kampanya);
        kayit.setOlusturan(kullanici);
        kayit.setDurum(request.durum());
        kayit.setAciklama(request.aciklama().trim());
        kayit.setTeslimTarihi(
                request.teslimTarihi() != null
                        ? request.teslimTarihi()
                        : (request.durum() == TeslimDurumu.TESLIM_EDILDI ? LocalDateTime.now() : null)
        );
        kayit.setKanitDosyaAdi(request.kanitDosyaAdi());
        if (request.kanitOzeti() != null && !request.kanitOzeti().isBlank()) {
            kayit.setKanitHash(sha256Hex(request.kanitOzeti().trim()));
        }

        TeslimKaydi kaydedilen = teslimKaydiRepository.save(kayit);
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(kaydedilen));
    }

    @GetMapping("/kampanya/{kampanyaId}")
    public ResponseEntity<List<TeslimResponse>> kampanyaTeslimleri(@PathVariable Long kampanyaId) {
        List<TeslimResponse> liste = teslimKaydiRepository
                .findByKampanya_IdOrderByOlusturmaTarihiDesc(kampanyaId)
                .stream()
                .map(this::toResponse)
                .toList();
        return ResponseEntity.ok(liste);
    }

    private TeslimResponse toResponse(TeslimKaydi k) {
        return new TeslimResponse(
                k.getId(),
                k.getKampanya().getId(),
                k.getDurum(),
                k.getAciklama(),
                k.getTeslimTarihi(),
                k.getKanitDosyaAdi(),
                k.getKanitHash(),
                k.getTransactionHash(),
                k.getOlusturmaTarihi()
        );
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algoritması bulunamadı.", e);
        }
    }
}
