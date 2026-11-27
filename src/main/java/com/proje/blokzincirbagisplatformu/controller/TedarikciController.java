
package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.dto.request.TedarikciRequest;
import com.proje.blokzincirbagisplatformu.dto.request.TedarikciGuncelleRequest;
import com.proje.blokzincirbagisplatformu.dto.response.TedarikciResponse;
import com.proje.blokzincirbagisplatformu.mapper.TedarikciMapper;
import com.proje.blokzincirbagisplatformu.model.Tedarikci;
import com.proje.blokzincirbagisplatformu.service.TedarikciService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tedarikciler")
@RequiredArgsConstructor
public class TedarikciController {

    private final TedarikciService tedarikciService;
    private final TedarikciMapper tedarikciMapper;

    // Yeni tedarikçi ekleme
    @PostMapping
    public ResponseEntity<TedarikciResponse> tedarikciEkle(
            @Valid @RequestBody TedarikciRequest request) {

        Tedarikci tedarikci =
                tedarikciMapper.requestToEntity(request);

        Tedarikci kaydedilen =
                tedarikciService.kaydet(tedarikci);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(tedarikciMapper.entityToResponse(kaydedilen));
    }

    // Tüm tedarikçileri listeleme
    @GetMapping
    public ResponseEntity<List<TedarikciResponse>> tumTedarikcileriGetir() {

        List<TedarikciResponse> cevap =
                tedarikciService.tumunuGetir()
                        .stream()
                        .map(tedarikciMapper::entityToResponse)
                        .toList();

        return ResponseEntity.ok(cevap);
    }

    // ID ile tedarikçi getirme
    @GetMapping("/{id}")
    public ResponseEntity<TedarikciResponse> tedarikciGetir(
            @PathVariable Long id) {

        Tedarikci tedarikci =
                tedarikciService.idIleGetir(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Tedarikçi bulunamadı. ID: " + id
                                )
                        );

        return ResponseEntity.ok(
                tedarikciMapper.entityToResponse(tedarikci)
        );
    }

    // Tedarikçi güncelleme
    @PutMapping("/{id}")
    public ResponseEntity<TedarikciResponse> tedarikciGuncelle(
            @PathVariable Long id,
            @Valid @RequestBody TedarikciGuncelleRequest request) {

        Tedarikci mevcut =
                tedarikciService.idIleGetir(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Tedarikçi bulunamadı. ID: " + id
                                )
                        );

        tedarikciMapper.guncelleRequestToEntity(request, mevcut);

        Tedarikci guncellenen =
                tedarikciService.kaydet(mevcut);

        return ResponseEntity.ok(
                tedarikciMapper.entityToResponse(guncellenen)
        );
    }

    // Tedarikçi aktiflik durumunu güncelleme
    @PatchMapping("/{id}/durum")
    public ResponseEntity<TedarikciResponse> durumGuncelle(
            @PathVariable Long id,
            @RequestParam Boolean aktif) {

        Tedarikci tedarikci =
                tedarikciService.durumGuncelle(id, aktif);

        return ResponseEntity.ok(
                tedarikciMapper.entityToResponse(tedarikci)
        );
    }
}
