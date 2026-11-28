
package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.BildirimDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BildirimTuru;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.dto.response.BildirimResponse;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.service.BildirimService;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/bildirimlerim")
@Validated
public class BildirimController {

    private final BildirimService bildirimService;
    private final CuzdanRepository cuzdanRepository;

    public BildirimController(
            BildirimService bildirimService,
            CuzdanRepository cuzdanRepository
    ) {
        this.bildirimService = bildirimService;
        this.cuzdanRepository = cuzdanRepository;
    }

    // Giriş yapan kullanıcının aktif ve doğrulanmış cüzdanından kullanıcıyı bulur.
    private Kullanici girisYapanKullaniciyiGetir(String cuzdanAdresi) {

        if (cuzdanAdresi == null || cuzdanAdresi.isBlank()) {
            throw new IllegalArgumentException(
                    "Giriş yapan cüzdan adresi bulunamadı."
            );
        }

        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Cüzdan bulunamadı."
                ));

        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI) {
            throw new IllegalArgumentException(
                    "Bildirimlere erişmek için cüzdan doğrulanmış olmalıdır."
            );
        }

        Kullanici kullanici = cuzdan.getKullanici();

        if (kullanici == null
                || kullanici.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new IllegalArgumentException(
                    "Aktif kullanıcı hesabı bulunamadı."
            );
        }

        return kullanici;
    }

    // Sayfalama oluşturur.
    private Pageable sayfalamaOlustur(int page, int size) {
        return PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "olusturmaTarihi")
        );
    }

    // 1. Kullanıcının tüm bildirimleri
    @GetMapping
    public ResponseEntity<Page<BildirimResponse>> bildirimleriGetir(
            @AuthenticationPrincipal String cuzdanAdresi,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size
    ) {
        Kullanici kullanici =
                girisYapanKullaniciyiGetir(cuzdanAdresi);

        return ResponseEntity.ok(
                bildirimService.kullaniciIdIleGetir(
                        kullanici.getId(),
                        sayfalamaOlustur(page, size)
                )
        );
    }

    // 2. Kullanıcının belirli durumdaki bildirimleri
    @GetMapping("/durum/{durum}")
    public ResponseEntity<Page<BildirimResponse>> durumaGoreGetir(
            @AuthenticationPrincipal String cuzdanAdresi,
            @PathVariable BildirimDurumu durum,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size
    ) {
        Kullanici kullanici =
                girisYapanKullaniciyiGetir(cuzdanAdresi);

        return ResponseEntity.ok(
                bildirimService.kullaniciDurumTarihSiraliGetir(
                        kullanici.getId(),
                        durum,
                        sayfalamaOlustur(page, size)
                )
        );
    }

    // 3. Kullanıcının belirli türdeki bildirimleri
    @GetMapping("/tur/{tur}")
    public ResponseEntity<Page<BildirimResponse>> tureGoreGetir(
            @AuthenticationPrincipal String cuzdanAdresi,
            @PathVariable("tur") BildirimTuru bildirimTuru,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size
    ) {
        Kullanici kullanici =
                girisYapanKullaniciyiGetir(cuzdanAdresi);

        return ResponseEntity.ok(
                bildirimService.kullaniciVeTurIleGetir(
                        kullanici.getId(),
                        bildirimTuru,
                        sayfalamaOlustur(page, size)
                )
        );
    }

    // 4. Kullanıcının tarih aralığındaki bildirimleri
    @GetMapping("/tarih-araligi")
    public ResponseEntity<Page<BildirimResponse>> tarihAraliginaGoreGetir(
            @AuthenticationPrincipal String cuzdanAdresi,
            @RequestParam LocalDateTime baslangic,
            @RequestParam LocalDateTime bitis,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size
    ) {
        if (baslangic.isAfter(bitis)) {
            throw new IllegalArgumentException(
                    "Başlangıç tarihi bitiş tarihinden sonra olamaz."
            );
        }

        Kullanici kullanici =
                girisYapanKullaniciyiGetir(cuzdanAdresi);

        return ResponseEntity.ok(
                bildirimService.kullaniciTarihAraligiIleGetir(
                        kullanici.getId(),
                        baslangic,
                        bitis,
                        sayfalamaOlustur(page, size)
                )
        );
    }

    // 5. Kullanıcının okunmamış bildirim sayısı
    @GetMapping("/okunmamis-sayisi")
    public ResponseEntity<Long> okunmamisBildirimSayisi(
            @AuthenticationPrincipal String cuzdanAdresi
    ) {
        Kullanici kullanici =
                girisYapanKullaniciyiGetir(cuzdanAdresi);

        long sayi = bildirimService.okunmamisBildirimSayisi(
                kullanici.getId(),
                BildirimDurumu.OKUNMADI
        );

        return ResponseEntity.ok(sayi);
    }

    // 6. Kullanıcının en yeni bildirimleri
    @GetMapping("/en-yeni")
    public ResponseEntity<Page<BildirimResponse>> enYeniBildirimleriGetir(
            @AuthenticationPrincipal String cuzdanAdresi,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size
    ) {
        Kullanici kullanici =
                girisYapanKullaniciyiGetir(cuzdanAdresi);

        return ResponseEntity.ok(
                bildirimService.enYeniBildirimleriGetir(
                        kullanici.getId(),
                        sayfalamaOlustur(page, size)
                )
        );
    }

    // 7. Bildirimi okundu olarak işaretle
    @PatchMapping("/{bildirimId}/okundu")
    public ResponseEntity<BildirimResponse> okunduIsaretle(
            @AuthenticationPrincipal String cuzdanAdresi,
            @PathVariable @Min(1) Long bildirimId
    ) {
        Kullanici kullanici =
                girisYapanKullaniciyiGetir(cuzdanAdresi);

        // Bildirimin giriş yapan kullanıcıya ait olduğunu kontrol et.
        if (!bildirimService.kullaniciyaAitMi(
                bildirimId,
                kullanici.getId()
        )) {
            throw new IllegalArgumentException(
                    "Bu bildirim bulunamadı veya size ait değil."
            );
        }

        return ResponseEntity.ok(
                bildirimService.okunduIsaretle(
                        bildirimId, kullanici.getId())
        );
    }
}
