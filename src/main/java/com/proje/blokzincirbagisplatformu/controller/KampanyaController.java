package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.dto.request.KampanyaRequest;
import com.proje.blokzincirbagisplatformu.dto.response.KampanyaResponse;
import com.proje.blokzincirbagisplatformu.mapper.KampanyaMapper;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.service.KampanyaService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/kampanyalar")
public class KampanyaController {

    private final KampanyaService kampanyaService;
    private final KampanyaMapper kampanyaMapper;
    private final CuzdanRepository cuzdanRepository;

    public KampanyaController(
            KampanyaService kampanyaService,
            KampanyaMapper kampanyaMapper,
            CuzdanRepository cuzdanRepository) {
        this.kampanyaService = kampanyaService;
        this.kampanyaMapper = kampanyaMapper;
        this.cuzdanRepository = cuzdanRepository;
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
                kampanyaService.kampanyaOlustur(request);

        KampanyaResponse response =
                kampanyaMapper.entityToResponse(kampanya);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // Tüm kampanyaları listeleme (Genel erişim)
    @GetMapping
    public ResponseEntity<List<KampanyaResponse>> tumKampanyalariGetir() {

        List<KampanyaResponse> kampanyalar =
                kampanyaService.tumunuGetir()
                        .stream()
                        .map(kampanyaMapper::entityToResponse)
                        .toList();

        return ResponseEntity.ok(kampanyalar);
    }

    // ID ile kampanya getirme
    @GetMapping("/{id}")
    public ResponseEntity<KampanyaResponse> idIleGetir(@PathVariable Long id) {

        Kampanya kampanya = kampanyaService.kurumuylaBirlikteBul(id)
                .orElseThrow(() -> new RuntimeException("Kampanya bulunamadı. ID: " + id));

        KampanyaResponse response = kampanyaMapper.entityToResponse(kampanya);

        return ResponseEntity.ok(response);
    }
}
