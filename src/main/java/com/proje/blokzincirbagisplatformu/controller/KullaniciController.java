package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.dto.request.KullaniciKayitRequest;
import com.proje.blokzincirbagisplatformu.dto.response.KullaniciResponse;
import com.proje.blokzincirbagisplatformu.mapper.KullaniciMapper;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.service.KullaniciService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/kullanicilar")
public class KullaniciController {

    private final KullaniciService kullaniciService;
    private final KullaniciMapper kullaniciMapper;
    private final CuzdanRepository cuzdanRepository;

    public KullaniciController(
            KullaniciService kullaniciService,
            KullaniciMapper kullaniciMapper,
            CuzdanRepository cuzdanRepository) {
        this.kullaniciService = kullaniciService;
        this.kullaniciMapper = kullaniciMapper;
        this.cuzdanRepository = cuzdanRepository;
    }

    @PostMapping("/kayit")
    public ResponseEntity<KullaniciResponse> kayitOlustur(
            @jakarta.validation.Valid
            @RequestBody KullaniciKayitRequest request
    ) {
        Kullanici kullanici = kullaniciService.kayitOlustur(request);
        return ResponseEntity
                .status(org.springframework.http.HttpStatus.CREATED)
                .body(kullaniciMapper.entityToResponse(kullanici));
    }

    // Giriş yapan kullanıcının kendi profilini getir
    @GetMapping("/profil")
    public ResponseEntity<KullaniciResponse> profilGetir(
            @AuthenticationPrincipal String cuzdanAdresi) {

        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() -> new AccessDeniedException("Cüzdan sistemde bulunamadı."));

        Kullanici kullanici = cuzdan.getKullanici();
        if (kullanici == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(kullaniciMapper.entityToResponse(kullanici));
    }

    // Tüm kullanıcıları listele - Sadece Sistem Yöneticisi
    @GetMapping
    @PreAuthorize("hasRole('SISTEM_YONETICISI')")
    public ResponseEntity<List<KullaniciResponse>> tumunuGetir() {

        List<KullaniciResponse> kullanicilar =
                kullaniciService.tumunuGetir()
                        .stream()
                        .map(kullaniciMapper::entityToResponse)
                        .toList();

        return ResponseEntity.ok(kullanicilar);
    }

    // ID ile kullanıcı getir - Sistem yöneticisi veya kullanıcının kendisi (IDOR koruması)
    @GetMapping("/{id}")
    public ResponseEntity<KullaniciResponse> idIleGetir(
            @PathVariable Long id,
            @AuthenticationPrincipal String cuzdanAdresi,
            Authentication authentication) {

        boolean isAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SISTEM_YONETICISI"));

        if (!isAdmin) {
            Cuzdan cuzdan = cuzdanRepository
                    .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                    .orElseThrow(() -> new AccessDeniedException("Yetkisiz erişim."));

            if (cuzdan.getKullanici() == null || !cuzdan.getKullanici().getId().equals(id)) {
                throw new AccessDeniedException("Yalnızca kendi profilinize erişebilirsiniz.");
            }
        }

        return kullaniciService.idIleGetir(id)
                .map(kullaniciMapper::entityToResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // E-posta ile kullanıcı getir - Sadece Sistem Yöneticisi
    @GetMapping("/email")
    @PreAuthorize("hasRole('SISTEM_YONETICISI')")
    public ResponseEntity<KullaniciResponse> emailIleGetir(
            @RequestParam String email) {

        return kullaniciService.emailIleGetir(email)
                .map(kullaniciMapper::entityToResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // E-posta kayıtlı mı kontrol et
    @GetMapping("/email-kontrol")
    @PreAuthorize("hasRole('SISTEM_YONETICISI')")
    public ResponseEntity<Boolean> emailKayitliMi(
            @RequestParam String email) {

        return ResponseEntity.ok(
                kullaniciService.emailKayitliMi(email)
        );
    }

    // Hesap durumuna göre kullanıcıları listele - Sadece Sistem Yöneticisi
    @GetMapping("/hesap-durumu")
    @PreAuthorize("hasRole('SISTEM_YONETICISI')")
    public ResponseEntity<Page<KullaniciResponse>> hesapDurumunaGoreGetir(
            @RequestParam HesapDurumu hesapDurumu,
            Pageable pageable) {

        Page<KullaniciResponse> sonuc =
                kullaniciService.hesapDurumunaGoreGetir(hesapDurumu, pageable)
                        .map(kullaniciMapper::entityToResponse);

        return ResponseEntity.ok(sonuc);
    }

    // Role göre kullanıcıları listele - Sadece Sistem Yöneticisi
    @GetMapping("/rol")
    @PreAuthorize("hasRole('SISTEM_YONETICISI')")
    public ResponseEntity<Page<KullaniciResponse>> roleGoreGetir(
            @RequestParam KullaniciRol rol,
            Pageable pageable) {

        Page<KullaniciResponse> sonuc =
                kullaniciService.roleGoreGetir(rol, pageable)
                        .map(kullaniciMapper::entityToResponse);

        return ResponseEntity.ok(sonuc);
    }

    // Kuruma bağlı kullanıcıları listele - Sistem Yöneticisi veya Kurum Yöneticisi
    @GetMapping("/kurum/{kurumId}")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI')")
    public ResponseEntity<Page<KullaniciResponse>> kurumIdIleGetir(
            @PathVariable Long kurumId,
            Pageable pageable,
            @AuthenticationPrincipal String cuzdanAdresi) {

        Page<KullaniciResponse> sonuc =
                kullaniciService.kurumIdIleGetir(
                        kurumId, pageable, cuzdanAdresi)
                        .map(kullaniciMapper::entityToResponse);

        return ResponseEntity.ok(sonuc);
    }

    // Kurum ve hesap durumuna göre filtrele
    @GetMapping("/kurum/{kurumId}/hesap-durumu")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI')")
    public ResponseEntity<Page<KullaniciResponse>> kurumVeHesapDurumunaGoreGetir(
            @PathVariable Long kurumId,
            @RequestParam HesapDurumu hesapDurumu,
            Pageable pageable,
            @AuthenticationPrincipal String cuzdanAdresi) {

        Page<KullaniciResponse> sonuc =
                kullaniciService.kurumVeHesapDurumunaGoreGetir(
                                kurumId, hesapDurumu, pageable,
                                cuzdanAdresi)
                        .map(kullaniciMapper::entityToResponse);

        return ResponseEntity.ok(sonuc);
    }

    // Ad, soyad veya e-postaya göre arama - Sistem Yöneticisi
    @GetMapping("/ara")
    @PreAuthorize("hasRole('SISTEM_YONETICISI')")
    public ResponseEntity<Page<KullaniciResponse>> ara(
            @RequestParam String arama,
            Pageable pageable) {

        Page<KullaniciResponse> sonuc =
                kullaniciService.ara(arama, pageable)
                        .map(kullaniciMapper::entityToResponse);

        return ResponseEntity.ok(sonuc);
    }

    // Tarih aralığına göre kullanıcıları getir - Sistem Yöneticisi
    @GetMapping("/tarih-araligi")
    @PreAuthorize("hasRole('SISTEM_YONETICISI')")
    public ResponseEntity<List<KullaniciResponse>> tarihAraligiIleGetir(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime baslangic,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime bitis) {

        List<KullaniciResponse> sonuc =
                kullaniciService.tarihAraligiIleGetir(baslangic, bitis)
                        .stream()
                        .map(kullaniciMapper::entityToResponse)
                        .toList();

        return ResponseEntity.ok(sonuc);
    }

    // Kurumu olmayan kullanıcıları listele - Sistem Yöneticisi
    @GetMapping("/kurumsuz")
    @PreAuthorize("hasRole('SISTEM_YONETICISI')")
    public ResponseEntity<Page<KullaniciResponse>> kurumsuzKullanicilar(
            Pageable pageable) {

        Page<KullaniciResponse> sonuc =
                kullaniciService.kurumsuKullanicilar(pageable)
                        .map(kullaniciMapper::entityToResponse);

        return ResponseEntity.ok(sonuc);
    }

    // Kurumdaki belirli role sahip kullanıcı sayısı
    @GetMapping("/kurum/{kurumId}/rol-sayisi")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI')")
    public ResponseEntity<Long> kurumRolluKullaniciSayisi(
            @PathVariable Long kurumId,
            @RequestParam KullaniciRol rol,
            @AuthenticationPrincipal String cuzdanAdresi) {

        return ResponseEntity.ok(
                kullaniciService.kurumRolluKullaniciSayisi(
                        kurumId, rol, cuzdanAdresi)
        );
    }

    // Kurumdaki belirli hesap durumuna sahip kullanıcı sayısı
    @GetMapping("/kurum/{kurumId}/hesap-sayisi")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI')")
    public ResponseEntity<Long> kurumAktifHesapSayisi(
            @PathVariable Long kurumId,
            @RequestParam HesapDurumu hesapDurumu,
            @AuthenticationPrincipal String cuzdanAdresi) {

        return ResponseEntity.ok(
                kullaniciService.kurumAktifHesapSayisi(
                        kurumId, hesapDurumu, cuzdanAdresi)
        );
    }

    // Kullanıcı hesap durumunu güncelle - Sadece Sistem Yöneticisi
    @PatchMapping("/{id}/hesap-durumu")
    @PreAuthorize("hasRole('SISTEM_YONETICISI')")
    public ResponseEntity<KullaniciResponse> hesapDurumunuGuncelle(
            @PathVariable Long id,
            @RequestParam HesapDurumu yeniDurum) {

        Kullanici kullanici =
                kullaniciService.hesapDurumunuGuncelle(id, yeniDurum);

        return ResponseEntity.ok(
                kullaniciMapper.entityToResponse(kullanici)
        );
    }

    // Kullanıcı sil - Sadece Sistem Yöneticisi
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('SISTEM_YONETICISI')")
    public ResponseEntity<Void> sil(@PathVariable Long id) {

        kullaniciService.sil(id);

        return ResponseEntity.noContent().build();
    }
}
