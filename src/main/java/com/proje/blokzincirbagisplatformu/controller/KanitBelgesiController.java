
package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.dto.request.KanitBelgesiRequest;
import com.proje.blokzincirbagisplatformu.dto.response.KanitBelgesiResponse;
import com.proje.blokzincirbagisplatformu.model.KanitBelgesi;
import com.proje.blokzincirbagisplatformu.model.enums.BelgeTuru;
import com.proje.blokzincirbagisplatformu.service.KanitBelgesiDosyaService;
import com.proje.blokzincirbagisplatformu.service.KanitBelgesiService;

import jakarta.validation.Valid;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/kanit-belgeleri")
public class KanitBelgesiController {

    private final KanitBelgesiService kanitBelgesiService;
    private final KanitBelgesiDosyaService kanitBelgesiDosyaService;

    public KanitBelgesiController(
            KanitBelgesiService kanitBelgesiService,
            KanitBelgesiDosyaService kanitBelgesiDosyaService
    ) {
        this.kanitBelgesiService = kanitBelgesiService;
        this.kanitBelgesiDosyaService = kanitBelgesiDosyaService;
    }

    // 1. Kanıt belgesi yükle
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<KanitBelgesiResponse> belgeYukle(
            @RequestPart("dosya") MultipartFile dosya,
            @Valid @RequestPart("bilgiler") KanitBelgesiRequest request,
            @AuthenticationPrincipal String cuzdanAdresi
    ) {
        KanitBelgesiResponse response =
                kanitBelgesiService.belgeYukle(
                        dosya,
                        request,
                        cuzdanAdresi
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // 2. Harcamaya ait kanıt belgelerini listele
    @GetMapping("/harcama/{harcamaId}")
    public ResponseEntity<List<KanitBelgesi>> harcamaBelgeleriniGetir(
            @PathVariable Long harcamaId
    ) {
        return ResponseEntity.ok(
                kanitBelgesiService.harcamaIdIleGetir(harcamaId)
        );
    }

    // 3. Belge detayını getir
    @GetMapping("/{belgeId}")
    public ResponseEntity<KanitBelgesi> belgeDetayiniGetir(
            @PathVariable Long belgeId
    ) {
        return kanitBelgesiService.detayliGetir(belgeId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // 4. Dosya hash bilgisine göre belgeleri getir
    @GetMapping("/hash/{dosyaHash}")
    public ResponseEntity<List<KanitBelgesi>> hashIleGetir(
            @PathVariable String dosyaHash
    ) {
        return ResponseEntity.ok(
                kanitBelgesiService.dosyaHashIleGetir(dosyaHash)
        );
    }

    // 5. Yükleyen kullanıcıya göre belgeleri getir
    @GetMapping("/kullanici/{kullaniciId}")
    public ResponseEntity<Page<KanitBelgesi>> kullaniciBelgeleriniGetir(
            @PathVariable Long kullaniciId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = sayfalamaOlustur(page, size);

        return ResponseEntity.ok(
                kanitBelgesiService.yukleyenIdIleGetir(
                        kullaniciId,
                        pageable
                )
        );
    }

    // 6. Belge türüne göre listele
    @GetMapping("/tur/{belgeTuru}")
    public ResponseEntity<Page<KanitBelgesi>> belgeTuruneGoreGetir(
            @PathVariable BelgeTuru belgeTuru,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = sayfalamaOlustur(page, size);

        return ResponseEntity.ok(
                kanitBelgesiService.belgeTuruIleGetir(
                        belgeTuru,
                        pageable
                )
        );
    }

    // 7. Harcama ve belge türüne göre listele
    @GetMapping("/harcama/{harcamaId}/tur/{belgeTuru}")
    public ResponseEntity<List<KanitBelgesi>> harcamaVeTuruneGoreGetir(
            @PathVariable Long harcamaId,
            @PathVariable BelgeTuru belgeTuru
    ) {
        return ResponseEntity.ok(
                kanitBelgesiService.harcamaVeBelgeTuruIleGetir(
                        harcamaId,
                        belgeTuru
                )
        );
    }

    // 8. Tarih aralığına göre listele
    @GetMapping("/tarih-araligi")
    public ResponseEntity<Page<KanitBelgesi>> tarihAraliginaGoreGetir(
            @RequestParam LocalDateTime baslangic,
            @RequestParam LocalDateTime bitis,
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
                kanitBelgesiService.tarihAraligiIleGetir(
                        baslangic,
                        bitis,
                        pageable
                )
        );
    }

    // 9. Harcamanın belge durumunu kontrol et
    @GetMapping("/kontrol/harcama/{harcamaId}")
    public ResponseEntity<Boolean> harcamaBelgesiVarMi(
            @PathVariable Long harcamaId
    ) {
        return ResponseEntity.ok(
                kanitBelgesiService.harcamaBelgesiVarMi(harcamaId)
        );
    }

    // 10. Kullanıcının harcamaya belge yükleyip yüklemediğini kontrol et
    @GetMapping("/kontrol/kullanici")
    public ResponseEntity<Boolean> kullaniciBelgeYuklemisMi(
            @RequestParam Long harcamaId,
            @RequestParam Long kullaniciId
    ) {
        return ResponseEntity.ok(
                kanitBelgesiService.kullaniciHarcamaBelgesiVarMi(
                        harcamaId,
                        kullaniciId
                )
        );
    }

    // 11. Harcamaya yüklenen belge sayısı
    @GetMapping("/harcama/{harcamaId}/sayi")
    public ResponseEntity<Long> harcamaBelgeSayisi(
            @PathVariable Long harcamaId
    ) {
        return ResponseEntity.ok(
                kanitBelgesiService.harcamaBelgeSayisi(harcamaId)
        );
    }

    // 12. Kanıt belgesini indir
    @GetMapping("/{belgeId}/indir")
    public ResponseEntity<ByteArrayResource> belgeIndir(
            @PathVariable Long belgeId,
            @AuthenticationPrincipal String cuzdanAdresi
    ) {
        byte[] dosyaIcerigi =
                kanitBelgesiService.belgeDosyasiniIndir(
                        belgeId,
                        cuzdanAdresi
                );

        KanitBelgesi belge = kanitBelgesiService.detayliGetir(belgeId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Kanıt belgesi bulunamadı."
                ));

        String mimeType = kanitBelgesiDosyaService.mimeTypeGetir(
                belge.getDosyaAdi()
        );

        ByteArrayResource resource =
                new ByteArrayResource(dosyaIcerigi);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(mimeType))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(
                                        belge.getDosyaAdi(),
                                        StandardCharsets.UTF_8
                                )
                                .build()
                                .toString()
                )
                .contentLength(dosyaIcerigi.length)
                .body(resource);
    }

    private Pageable sayfalamaOlustur(int page, int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Sayfa numarası 0 veya daha büyük, "
                            + "sayfa boyutu 1-100 arasında olmalıdır."
            );
        }

        return PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "yuklenmeTarihi")
        );
    }
}

