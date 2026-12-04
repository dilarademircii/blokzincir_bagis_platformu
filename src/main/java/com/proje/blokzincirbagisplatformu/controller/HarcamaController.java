
package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.exception.EntityNotFoundException;
import com.proje.blokzincirbagisplatformu.mapper.HarcamaMapper;
import com.proje.blokzincirbagisplatformu.model.Harcama;
import com.proje.blokzincirbagisplatformu.model.enums.HarcamaDurumu;
import com.proje.blokzincirbagisplatformu.service.HarcamaService;
import com.proje.blokzincirbagisplatformu.dto.request.HarcamaRequest;
import com.proje.blokzincirbagisplatformu.dto.response.HarcamaResponse;
import com.proje.blokzincirbagisplatformu.dto.request.HarcamaBlockchainTransactionRequest;
import com.proje.blokzincirbagisplatformu.dto.response.HarcamaBlockchainCallResponse;
import com.proje.blokzincirbagisplatformu.dto.response.HarcamaBlockchainResponse;
import com.proje.blokzincirbagisplatformu.service.HarcamaBlockchainService;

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

import java.math.BigDecimal;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/harcamalar")
public class HarcamaController {

    private final HarcamaService harcamaService;
    private final HarcamaMapper harcamaMapper;
    private final HarcamaBlockchainService harcamaBlockchainService;

    public HarcamaController(
            HarcamaService harcamaService,
            HarcamaMapper harcamaMapper,
            HarcamaBlockchainService harcamaBlockchainService) {

        this.harcamaService = harcamaService;
        this.harcamaMapper = harcamaMapper;
        this.harcamaBlockchainService = harcamaBlockchainService;
    }

    @GetMapping("/{id}/blockchain/proposal")
    @PreAuthorize("hasRole('KURUM_YONETICISI')")
    public ResponseEntity<HarcamaBlockchainCallResponse> blockchainProposal(
            @PathVariable Long id,
            @AuthenticationPrincipal String cuzdanAdresi) {
        return ResponseEntity.ok(
                harcamaBlockchainService.proposeCall(id, cuzdanAdresi));
    }

    @GetMapping("/{id}/blockchain/approval")
    @PreAuthorize("hasRole('SISTEM_YONETICISI')")
    public ResponseEntity<HarcamaBlockchainCallResponse> blockchainApproval(
            @PathVariable Long id,
            @AuthenticationPrincipal String cuzdanAdresi) {
        return ResponseEntity.ok(
                harcamaBlockchainService.approvalCall(id, cuzdanAdresi));
    }

    @PostMapping("/{id}/blockchain/confirm")
    @PreAuthorize("hasRole('SISTEM_YONETICISI')")
    public ResponseEntity<HarcamaBlockchainResponse> blockchainConfirm(
            @PathVariable Long id,
            @jakarta.validation.Valid @RequestBody
            HarcamaBlockchainTransactionRequest request,
            @AuthenticationPrincipal String cuzdanAdresi) {
        return ResponseEntity.ok(
                harcamaBlockchainService.transactionDogrulaVeKaydet(
                        id, request.transactionHash(), cuzdanAdresi));
    }

    // Ortak sayfalama ve sıralama metodu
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
                Sort.by(Sort.Direction.DESC, "olusturmaTarihi")
        );
    }

    // Yeni harcama oluşturma
    @PostMapping
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI')")
    public ResponseEntity<HarcamaResponse> harcamaOlustur(
            @Valid @RequestBody HarcamaRequest request,
            @AuthenticationPrincipal String cuzdanAdresi) {

        Harcama harcama =
                harcamaService.harcamaOlustur(request, cuzdanAdresi);

        HarcamaResponse response =
                harcamaMapper.entityToResponse(harcama);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @PatchMapping("/{id}/gerceklesti")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI')")
    public ResponseEntity<HarcamaResponse> gerceklesmisOlarakIsaretle(
            @PathVariable Long id,
            @AuthenticationPrincipal String cuzdanAdresi) {
        return ResponseEntity.ok(harcamaMapper.entityToResponse(
                harcamaService.gerceklesmisOlarakIsaretle(
                        id, cuzdanAdresi)));
    }

    // Harcama detayını getirme
    @GetMapping("/{id}")
    public ResponseEntity<HarcamaResponse> harcamaDetayiniGetir(
            @PathVariable Long id,
            @AuthenticationPrincipal String cuzdanAdresi) {

        Harcama harcama = harcamaService.detayliGetir(id, cuzdanAdresi)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Harcama bulunamadı."
                        )
                );

        return ResponseEntity.ok(
                harcamaMapper.entityToResponse(harcama)
        );
    }

    // Kampanyaya göre harcamaları listeleme
    @GetMapping("/kampanya/{kampanyaId}")
    public ResponseEntity<Page<HarcamaResponse>> kampanyaHarcamalariniGetir(
            @PathVariable Long kampanyaId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal String cuzdanAdresi) {

        Pageable pageable = sayfalamaOlustur(page, size);

        Page<HarcamaResponse> response =
                harcamaService.kampanyaIdIleGetir(
                                kampanyaId, pageable, cuzdanAdresi)
                        .map(harcamaMapper::entityToResponse);

        return ResponseEntity.ok(response);
    }

    // Kullanıcıya göre harcamaları listeleme
    @GetMapping("/kullanici/{kullaniciId}")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Page<HarcamaResponse>> kullaniciHarcamalariniGetir(
            @PathVariable Long kullaniciId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = sayfalamaOlustur(page, size);

        Page<HarcamaResponse> response =
                harcamaService.olusturanIdIleGetir(kullaniciId, pageable)
                        .map(harcamaMapper::entityToResponse);

        return ResponseEntity.ok(response);
    }

    // Tedarikçiye göre harcamaları listeleme
    @GetMapping("/tedarikci/{tedarikciId}")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Page<HarcamaResponse>> tedarikciHarcamalariniGetir(
            @PathVariable Long tedarikciId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = sayfalamaOlustur(page, size);

        Page<HarcamaResponse> response =
                harcamaService.tedarikciIdIleGetir(tedarikciId, pageable)
                        .map(harcamaMapper::entityToResponse);

        return ResponseEntity.ok(response);
    }

    // Duruma göre harcamaları listeleme
    @GetMapping("/durum/{durum}")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Page<HarcamaResponse>> durumaGoreHarcamalariGetir(
            @PathVariable HarcamaDurumu durum,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = sayfalamaOlustur(page, size);

        Page<HarcamaResponse> response =
                harcamaService.durumaGoreGetir(durum, pageable)
                        .map(harcamaMapper::entityToResponse);

        return ResponseEntity.ok(response);
    }

    // Kampanya ve duruma göre harcamaları listeleme
    @GetMapping("/kampanya/{kampanyaId}/durum/{durum}")
    public ResponseEntity<Page<HarcamaResponse>> kampanyaVeDurumaGoreGetir(
            @PathVariable Long kampanyaId,
            @PathVariable HarcamaDurumu durum,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal String cuzdanAdresi) {

        Pageable pageable = sayfalamaOlustur(page, size);

        Page<HarcamaResponse> response =
                harcamaService.kampanyaVeDurumaGoreGetir(
                        kampanyaId, durum, pageable, cuzdanAdresi
                ).map(harcamaMapper::entityToResponse);

        return ResponseEntity.ok(response);
    }

    // Belirli tutar ve üzerindeki harcamaları listeleme
    @GetMapping("/tutar")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Page<HarcamaResponse>> tutarinUzerindekiler(
            @RequestParam BigDecimal tutar,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = sayfalamaOlustur(page, size);

        Page<HarcamaResponse> response =
                harcamaService.tutarinUzerindekiler(tutar, pageable)
                        .map(harcamaMapper::entityToResponse);

        return ResponseEntity.ok(response);
    }

    // Tarih aralığına göre harcamaları listeleme
    @GetMapping("/tarih-araligi")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Page<HarcamaResponse>> tarihAraliginaGoreGetir(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime baslangic,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime bitis,

            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        if (baslangic.isAfter(bitis)) {
            throw new IllegalArgumentException(
                    "Başlangıç tarihi bitiş tarihinden sonra olamaz."
            );
        }

        Pageable pageable = sayfalamaOlustur(page, size);

        Page<HarcamaResponse> response =
                harcamaService.tarihAraligiIleGetir(
                        baslangic, bitis, pageable
                ).map(harcamaMapper::entityToResponse);

        return ResponseEntity.ok(response);
    }

    // Gerçekleşmiş harcamaları listeleme
    @GetMapping("/gerceklesmis")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Page<HarcamaResponse>> gerceklesmisHarcamalariGetir(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = sayfalamaOlustur(page, size);

        Page<HarcamaResponse> response =
                harcamaService.gerceklesmisDurumdakiler(pageable)
                        .map(harcamaMapper::entityToResponse);

        return ResponseEntity.ok(response);
    }

    // Gerçekleşmemiş harcamaları listeleme
    @GetMapping("/gerceklesmemis")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Page<HarcamaResponse>> gerceklesmemisHarcamalariGetir(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = sayfalamaOlustur(page, size);

        Page<HarcamaResponse> response =
                harcamaService.gerceklesmemis(pageable)
                        .map(harcamaMapper::entityToResponse);

        return ResponseEntity.ok(response);
    }

    // Kampanyanın toplam harcama tutarını getirme
    @GetMapping("/kampanya/{kampanyaId}/toplam")
    public ResponseEntity<BigDecimal> kampanyaToplamHarcama(
            @PathVariable Long kampanyaId,
            @RequestParam HarcamaDurumu durum,
            @RequestParam String paraBirimi,
            @AuthenticationPrincipal String cuzdanAdresi) {

        BigDecimal toplam = harcamaService.kampanyaToplamHarcama(
                kampanyaId, durum, paraBirimi, cuzdanAdresi
        );

        return ResponseEntity.ok(toplam);
    }

    // Kampanyanın belirli durumdaki harcama sayısını getirme
    @GetMapping("/kampanya/{kampanyaId}/sayi")
    public ResponseEntity<Long> kampanyaHarcamaSayisi(
            @PathVariable Long kampanyaId,
            @RequestParam HarcamaDurumu durum,
            @AuthenticationPrincipal String cuzdanAdresi) {

        long sayi = harcamaService.kampanyaDurumluHarcamaSayisi(
                kampanyaId, durum, cuzdanAdresi
        );

        return ResponseEntity.ok(sayi);
    }

    // Harcamalarda başlık ve açıklamaya göre arama
    @GetMapping("/arama")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Page<HarcamaResponse>> harcamaAra(
            @RequestParam String arama,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = sayfalamaOlustur(page, size);

        Page<HarcamaResponse> response =
                harcamaService.ara(arama, pageable)
                        .map(harcamaMapper::entityToResponse);

        return ResponseEntity.ok(response);
    }

    // Kanıt belgeli harcamaları listeleme
    @GetMapping("/kanit-belgeli")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Page<HarcamaResponse>> kanitBelgeliHarcamalariGetir(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = sayfalamaOlustur(page, size);

        Page<HarcamaResponse> response =
                harcamaService.kanitBelgeliHarcamalar(pageable)
                        .map(harcamaMapper::entityToResponse);

        return ResponseEntity.ok(response);
    }

    // Kanıt belgesiz harcamaları listeleme
    @GetMapping("/kanit-belgesiz")
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'DENETCI')")
    public ResponseEntity<Page<HarcamaResponse>> kanitBelgesizHarcamalariGetir(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = sayfalamaOlustur(page, size);

        Page<HarcamaResponse> response =
                harcamaService.kanitBelgesizHarcamalar(pageable)
                        .map(harcamaMapper::entityToResponse);

        return ResponseEntity.ok(response);
    }
}
