
package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.dto.request.KampanyaRequest;
import com.proje.blokzincirbagisplatformu.dto.response.KampanyaResponse;
import com.proje.blokzincirbagisplatformu.mapper.KampanyaMapper;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.service.KampanyaService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/kampanyalar")
public class KampanyaController {

    private final KampanyaService kampanyaService;
    private final KampanyaMapper kampanyaMapper;

    public KampanyaController(
            KampanyaService kampanyaService,
            KampanyaMapper kampanyaMapper) {
        this.kampanyaService = kampanyaService;
        this.kampanyaMapper = kampanyaMapper;
    }

    // Kampanya oluşturma
    @PostMapping
    public ResponseEntity<KampanyaResponse> kampanyaOlustur(
            @Valid @RequestBody KampanyaRequest request) {

        Kampanya kampanya =
                kampanyaService.kampanyaOlustur(request);

        KampanyaResponse response =
                kampanyaMapper.entityToResponse(kampanya);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // Tüm kampanyaları listeleme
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
