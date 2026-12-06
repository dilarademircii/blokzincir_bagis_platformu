package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.dto.request.KampanyaRequest;
import com.proje.blokzincirbagisplatformu.dto.request.KampanyaKararRequest;
import com.proje.blokzincirbagisplatformu.dto.request.KampanyaGuncelleRequest;
import com.proje.blokzincirbagisplatformu.dto.response.KampanyaResponse;
import com.proje.blokzincirbagisplatformu.exception.EntityNotFoundException;
import com.proje.blokzincirbagisplatformu.mapper.KampanyaMapper;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.BagisDurumu;
import com.proje.blokzincirbagisplatformu.repository.BagisRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.service.KampanyaService;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/kampanyalar")
public class KampanyaController {

    private final KampanyaService kampanyaService;
    private final KampanyaMapper kampanyaMapper;
    private final CuzdanRepository cuzdanRepository;
    private final BagisRepository bagisRepository;

    public KampanyaController(
            KampanyaService kampanyaService,
            KampanyaMapper kampanyaMapper,
            CuzdanRepository cuzdanRepository) {
        this(kampanyaService, kampanyaMapper, cuzdanRepository, null);
    }

    @Autowired
    public KampanyaController(
            KampanyaService kampanyaService,
            KampanyaMapper kampanyaMapper,
            CuzdanRepository cuzdanRepository,
            BagisRepository bagisRepository) {
        this.kampanyaService = kampanyaService;
        this.kampanyaMapper = kampanyaMapper;
        this.cuzdanRepository = cuzdanRepository;
        this.bagisRepository = bagisRepository;
    }

    // Kampanya oluşturma - Sistem Yöneticisi veya Kurum Yöneticisi
    @PostMapping
    @PreAuthorize("hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI')")
    public ResponseEntity<KampanyaResponse> kampanyaOlustur(
            @Valid @RequestBody KampanyaRequest request,
            @AuthenticationPrincipal String cuzdanAdresi,
            Authentication authentication) {

        boolean isAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SISTEM_YONETICISI"));

        if (!isAdmin) {
            // Kurum yöneticisi yalnızca kendi kurumu adına kampanya açabilir
            Cuzdan cuzdan = cuzdanRepository
                    .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                    .orElseThrow(() -> new AccessDeniedException("Yetkisiz erişim."));

            Kullanici kullanici = cuzdan.getKullanici();
            if (kullanici == null || kullanici.getKurum() == null
                    || !kullanici.getKurum().getId().equals(request.kurumId())) {
                throw new AccessDeniedException("Yalnızca kendi kurumunuz adına kampanya oluşturabilirsiniz.");
            }
        }

        Kampanya kampanya =
                kampanyaService.kampanyaOlustur(request, cuzdanAdresi);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(responseOlustur(kampanya));
    }

    @PostMapping("/{id}/onaya-gonder")
    @PreAuthorize("hasRole('KURUM_YONETICISI')")
    public ResponseEntity<KampanyaResponse> onayaGonder(
            @PathVariable Long id,
            @AuthenticationPrincipal String cuzdanAdresi) {
        return ResponseEntity.ok(responseOlustur(
                kampanyaService.onayaGonder(id, cuzdanAdresi)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('KURUM_YONETICISI', 'SISTEM_YONETICISI')")
    public ResponseEntity<KampanyaResponse> kampanyaGuncelle(
            @PathVariable Long id,
            @Valid @RequestBody KampanyaGuncelleRequest request,
            @AuthenticationPrincipal String cuzdanAdresi) {
        return ResponseEntity.ok(responseOlustur(
                kampanyaService.kampanyaGuncelle(
                        id, request, cuzdanAdresi)));
    }

    @PatchMapping("/{id}/karar")
    @PreAuthorize("hasRole('SISTEM_YONETICISI')")
    public ResponseEntity<KampanyaResponse> kampanyaKarariVer(
            @PathVariable Long id,
            @Valid @RequestBody KampanyaKararRequest request,
            @AuthenticationPrincipal String cuzdanAdresi) {
        return ResponseEntity.ok(responseOlustur(
                kampanyaService.kampanyaKarariVer(id, request, cuzdanAdresi)));
    }

    @PatchMapping("/{id}/iptal")
    @PreAuthorize("hasAnyRole('KURUM_YONETICISI', 'SISTEM_YONETICISI')")
    public ResponseEntity<KampanyaResponse> iptalEt(
            @PathVariable Long id,
            @AuthenticationPrincipal String cuzdanAdresi) {
        return ResponseEntity.ok(responseOlustur(
                kampanyaService.iptalEt(id, cuzdanAdresi)));
    }

    // Tüm kampanyaları listeleme (Genel erişim)
    @GetMapping
    public ResponseEntity<List<KampanyaResponse>> tumKampanyalariGetir(
            Pageable pageable) {

        List<KampanyaResponse> kampanyalar =
                kampanyaService.durumaGoreGetir(
                                com.proje.blokzincirbagisplatformu.model.enums.KampanyaDurumu.AKTIF,
                                normalizeSwaggerSort(pageable))
                        .map(this::responseOlustur)
                        .getContent();

        return ResponseEntity.ok(kampanyalar);
    }

    private Pageable normalizeSwaggerSort(Pageable pageable) {
        List<Sort.Order> orders = pageable.getSort().stream()
                .filter(order -> !order.getProperty().isBlank())
                .filter(order -> !"[]".equals(order.getProperty()))
                .toList();
        if (orders.size() == pageable.getSort().stream().count()) {
            return pageable;
        }
        Sort sort = orders.isEmpty() ? Sort.unsorted() : Sort.by(orders);
        return PageRequest.of(
                pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    // ID ile kampanya getirme
    @GetMapping("/{id}")
    public ResponseEntity<KampanyaResponse> idIleGetir(
            @PathVariable Long id,
            @AuthenticationPrincipal String cuzdanAdresi) {

        Kampanya kampanya = kampanyaService.erisilebilirKampanyaGetir(
                        id, cuzdanAdresi)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Kampanya bulunamadı."));

        return ResponseEntity.ok(responseOlustur(kampanya));
    }

    private KampanyaResponse responseOlustur(Kampanya kampanya) {
        KampanyaResponse response = kampanyaMapper.entityToResponse(kampanya);
        if (response == null || bagisRepository == null || kampanya.getId() == null) {
            return response;
        }
        BigDecimal toplamBagis = bagisRepository.kampanyaBagisTutariGetir(
                kampanya.getId(), BagisDurumu.BASARILI);
        return new KampanyaResponse(
                response.id(),
                response.baslik(),
                response.aciklama(),
                response.hedefTutar(),
                response.paraBirimi(),
                response.durum(),
                response.kurumId(),
                response.kurumAdi(),
                toplamBagis != null ? toplamBagis : BigDecimal.ZERO,
                response.baslangicTarihi(),
                response.bitisTarihi(),
                response.olusturmaTarihi()
        );
    }
}
