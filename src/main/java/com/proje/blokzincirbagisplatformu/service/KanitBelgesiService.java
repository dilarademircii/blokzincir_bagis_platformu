
package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.dto.request.KanitBelgesiRequest;
import com.proje.blokzincirbagisplatformu.dto.response.KanitBelgesiResponse;
import com.proje.blokzincirbagisplatformu.model.KanitBelgesi;
import com.proje.blokzincirbagisplatformu.model.enums.BelgeTuru;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface KanitBelgesiService extends TemelService<KanitBelgesi> {

    // Dosya hash'i daha önce yüklenmiş mi?
    boolean dosyaHashKayitliMi(String dosyaHash);

    // Belge dosyasını indir
    byte[] belgeDosyasiniIndir(Long belgeId, String cuzdanAdresi);

    // Hash üzerinden belgeleri getir
    List<KanitBelgesiResponse> dosyaHashIleGetir(String dosyaHash);

    // Harcamaya ait belgeleri getir
    List<KanitBelgesiResponse> harcamaIdIleGetir(Long harcamaId);

    // Yükleyen kullanıcıya göre sayfalı listele
    Page<KanitBelgesiResponse> yukleyenIdIleGetir(
            Long kullaniciId,
            Pageable pageable
    );

    // Belge türüne göre sayfalı listele
    Page<KanitBelgesiResponse> belgeTuruIleGetir(
            BelgeTuru belgeTuru,
            Pageable pageable
    );

    // Harcama ve belge türüne göre listele
    List<KanitBelgesiResponse> harcamaVeBelgeTuruIleGetir(
            Long harcamaId,
            BelgeTuru belgeTuru
    );

    // Yeni belge yükle
    KanitBelgesiResponse belgeYukle(
            MultipartFile dosya,
            KanitBelgesiRequest request,
            String cuzdanAdresi
    );

    // Yüklenme tarihi aralığına göre sayfalı listele
    Page<KanitBelgesiResponse> tarihAraligiIleGetir(
            LocalDateTime baslangic,
            LocalDateTime bitis,
            Pageable pageable
    );

    // Harcamanın kanıt belgesi var mı?
    boolean harcamaBelgesiVarMi(Long harcamaId);

    // Belge detayını getir
    Optional<KanitBelgesiResponse> detayliGetir(Long belgeId);

    // Kullanıcı belirli harcamaya belge yüklemiş mi?
    boolean kullaniciHarcamaBelgesiVarMi(
            Long harcamaId,
            Long kullaniciId
    );

    // Harcamaya yüklenen belge sayısı
    long harcamaBelgeSayisi(Long harcamaId);
}
