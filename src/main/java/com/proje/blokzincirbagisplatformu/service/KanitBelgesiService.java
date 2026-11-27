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

    /** Dosya hash'i daha önce yüklenmiş mi? */
    boolean dosyaHashKayitliMi(String dosyaHash);
    byte[] belgeDosyasiniIndir(Long belgeId, String cuzdanAdresi);
    /** Hash üzerinden belgeleri bul */
    List<KanitBelgesi> dosyaHashIleGetir(String dosyaHash);

    /** Harcamaya ait kanıt belgeleri */
    List<KanitBelgesi> harcamaIdIleGetir(Long harcamaId);

    /** Yükleyen kullanıcıya göre listele */
    Page<KanitBelgesi> yukleyenIdIleGetir(Long kullaniciId, Pageable pageable);

    /** Belge türüne göre listele */
    Page<KanitBelgesi> belgeTuruIleGetir(BelgeTuru belgeTuru, Pageable pageable);

    /** Harcama ve belge türüne göre listele */
    List<KanitBelgesi> harcamaVeBelgeTuruIleGetir(Long harcamaId, BelgeTuru belgeTuru);
    KanitBelgesiResponse belgeYukle(
            MultipartFile dosya,
            KanitBelgesiRequest request,
            String cuzdanAdresi
    );
    /** Yüklenme tarihi aralığındaki belgeler */
    Page<KanitBelgesi> tarihAraligiIleGetir(LocalDateTime baslangic, LocalDateTime bitis, Pageable pageable);

    /** Harcamanın kanıt belgesi olup olmadığı */
    boolean harcamaBelgesiVarMi(Long harcamaId);

    /** Belgeyi harcama ve yükleyen bilgisiyle getir */
    Optional<KanitBelgesi> detayliGetir(Long belgeId);

    /** Belirli kullanıcının belirli harcamaya belge yükleyip yüklemediği */
    boolean kullaniciHarcamaBelgesiVarMi(Long harcamaId, Long kullaniciId);

    /** Bir harcamaya yüklenen belge sayısı */
    long harcamaBelgeSayisi(Long harcamaId);
}
