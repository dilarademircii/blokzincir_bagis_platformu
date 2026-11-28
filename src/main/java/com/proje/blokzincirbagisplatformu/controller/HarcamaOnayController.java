
package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.dto.request.HarcamaOnayRequest;
import com.proje.blokzincirbagisplatformu.dto.response.HarcamaOnayResponse;
import com.proje.blokzincirbagisplatformu.model.enums.OnayKarari;
import com.proje.blokzincirbagisplatformu.service.HarcamaOnayService;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/harcama-onaylari")
public class HarcamaOnayController {

    private final HarcamaOnayService harcamaOnayService;

    public HarcamaOnayController(
            HarcamaOnayService harcamaOnayService
    ) {
        this.harcamaOnayService = harcamaOnayService;
    }

    // 1. Harcamaya ait tüm onayları getir.
    @GetMapping("/harcama/{harcamaId}")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI', 'DENETCI')")
    public ResponseEntity<List<HarcamaOnayResponse>> harcamaIdIleGetir(
            @PathVariable Long harcamaId
    ) {
        return ResponseEntity.ok(
                harcamaOnayService.harcamaIdIleGetir(harcamaId)
        );
    }

    // 2. Onaylayan kullanıcının kararlarını getir.
    @GetMapping("/kullanici/{kullaniciId}")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Page<HarcamaOnayResponse>> onaylayanIdIleGetir(
            @PathVariable Long kullaniciId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = sayfalamaOlustur(page, size);

        return ResponseEntity.ok(
                harcamaOnayService.onaylayanIdIleGetir(
                        kullaniciId,
                        pageable
                )
        );
    }

    // 3. Karar türüne göre onayları getir.
    @GetMapping("/karar/{karar}")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Page<HarcamaOnayResponse>> kararIleGetir(
            @PathVariable OnayKarari karar,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = sayfalamaOlustur(page, size);

        return ResponseEntity.ok(
                harcamaOnayService.kararIleGetir(
                        karar,
                        pageable
                )
        );
    }

    // 4. Harcama ve karar türüne göre getir.
    @GetMapping("/harcama/{harcamaId}/karar/{karar}")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI', 'DENETCI')")
    public ResponseEntity<List<HarcamaOnayResponse>> harcamaVeKararIleGetir(
            @PathVariable Long harcamaId,
            @PathVariable OnayKarari karar
    ) {
        return ResponseEntity.ok(
                harcamaOnayService.harcamaVeKararIleGetir(
                        harcamaId,
                        karar
                )
        );
    }

    // 5. Kullanıcı harcamayı daha önce değerlendirmiş mi?
    @GetMapping("/kontrol/degerlendirmis-mi")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Boolean> kullaniciHarcamayiDegerlendirmisMi(
            @RequestParam Long harcamaId,
            @RequestParam Long kullaniciId
    ) {
        return ResponseEntity.ok(
                harcamaOnayService.kullaniciHarcamayiDegerlendirmisMi(
                        harcamaId,
                        kullaniciId
                )
        );
    }

    // 6. Kullanıcı belirli bir kararı vermiş mi?
    @GetMapping("/kontrol/karar-var-mi")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Boolean> kullaniciKarariVarMi(
            @RequestParam Long harcamaId,
            @RequestParam Long kullaniciId,
            @RequestParam OnayKarari karar
    ) {
        return ResponseEntity.ok(
                harcamaOnayService.kullaniciKarariVarMi(
                        harcamaId,
                        kullaniciId,
                        karar
                )
        );
    }

    // 7. Harcama için belirli kararın sayısını getir.
    @GetMapping("/harcama/{harcamaId}/karar-sayisi")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Long> harcamaKararSayisi(
            @PathVariable Long harcamaId,
            @RequestParam OnayKarari karar
    ) {
        return ResponseEntity.ok(
                harcamaOnayService.harcamaKararSayisi(
                        harcamaId,
                        karar
                )
        );
    }

    // 8. Tarih aralığına göre onayları getir.
    @GetMapping("/tarih-araligi")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Page<HarcamaOnayResponse>> tarihAraligiIleGetir(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime baslangic,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime bitis,

            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        if (baslangic.isAfter(bitis)) {
            throw new IllegalArgumentException(
                    "Başlangıç tarihi bitiş tarihinden sonra olamaz."
            );
        }

        Pageable pageable = sayfalamaOlustur(page, size);

        return ResponseEntity.ok(
                harcamaOnayService.tarihAraligiIleGetir(
                        baslangic,
                        bitis,
                        pageable
                )
        );
    }

    // 9. Harcamanın onay geçmişini getir.
    @GetMapping("/harcama/{harcamaId}/gecmis")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI', 'DENETCI')")
    public ResponseEntity<List<HarcamaOnayResponse>> harcamaOnayGecmisiniGetir(
            @PathVariable Long harcamaId
    ) {
        return ResponseEntity.ok(
                harcamaOnayService.harcamaOnayGecmisiniGetir(
                        harcamaId
                )
        );
    }

    // 10. Kullanıcının onay geçmişini getir.
    @GetMapping("/kullanici/{kullaniciId}/gecmis")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Page<HarcamaOnayResponse>> kullaniciOnayGecmisiniGetir(
            @PathVariable Long kullaniciId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = sayfalamaOlustur(page, size);

        return ResponseEntity.ok(
                harcamaOnayService.kullaniciOnayGecmisiniGetir(
                        kullaniciId,
                        pageable
                )
        );
    }

    // Sayfalama ve sıralama işlemi.
    private Pageable sayfalamaOlustur(int page, int size) {

        if (page < 0) {
            throw new IllegalArgumentException(
                    "Sayfa numarası negatif olamaz."
            );
        }

        if (size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Sayfa boyutu 1 ile 100 arasında olmalıdır."
            );
        }

        return PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "onayTarihi")
        );
    }

    // Harcama onay kararı oluştur.
    @PostMapping
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI')")
    public ResponseEntity<HarcamaOnayResponse> harcamaKarariVer(
            @Valid @RequestBody HarcamaOnayRequest request,
            @AuthenticationPrincipal String cuzdanAdresi
    ) {
        HarcamaOnayResponse response =
                harcamaOnayService.harcamaKarariVer(
                        request, cuzdanAdresi
                );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
