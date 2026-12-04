package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.dto.response.DenetimKaydiResponse;
import com.proje.blokzincirbagisplatformu.service.DenetimSorguService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/denetim-kayitlari")
@PreAuthorize("hasAnyRole('DENETCI', 'SISTEM_YONETICISI')")
public class DenetimKaydiController {

    private final DenetimSorguService denetimSorguService;

    public DenetimKaydiController(
            DenetimSorguService denetimSorguService) {
        this.denetimSorguService = denetimSorguService;
    }

    @GetMapping
    public ResponseEntity<Page<DenetimKaydiResponse>> listele(
            @AuthenticationPrincipal String cuzdanAdresi,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime baslangic,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime bitis,
            @RequestParam(required = false) String islemTuru,
            @RequestParam(required = false) Long kullaniciId,
            @RequestParam(required = false) String varlikTuru,
            @RequestParam(required = false) Long varlikId,
            @ParameterObject Pageable pageable) {
        return ResponseEntity.ok(denetimSorguService.filtrele(
                cuzdanAdresi, baslangic, bitis, islemTuru, kullaniciId,
                varlikTuru, varlikId, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DenetimKaydiResponse> detayGetir(
            @AuthenticationPrincipal String cuzdanAdresi,
            @PathVariable Long id) {
        return ResponseEntity.ok(
                denetimSorguService.detayGetir(cuzdanAdresi, id));
    }
}
