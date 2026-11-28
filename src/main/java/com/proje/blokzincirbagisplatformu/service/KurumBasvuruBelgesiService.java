package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.dto.response.KurumBasvuruBelgesiResponse;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface KurumBasvuruBelgesiService {

    KurumBasvuruBelgesiResponse belgeYukle(
            Long basvuruId, MultipartFile dosya, String cuzdanAdresi);

    List<KurumBasvuruBelgesiResponse> basvuruBelgeleriniGetir(
            Long basvuruId, String cuzdanAdresi);

    ResponseEntity<ByteArrayResource> belgeIndir(
            Long belgeId, String cuzdanAdresi);
}
