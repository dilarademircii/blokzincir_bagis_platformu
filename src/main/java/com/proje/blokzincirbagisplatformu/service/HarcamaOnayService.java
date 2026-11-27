
package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.dto.request.HarcamaOnayRequest;
import com.proje.blokzincirbagisplatformu.dto.response.HarcamaOnayResponse;
import com.proje.blokzincirbagisplatformu.model.enums.OnayKarari;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface HarcamaOnayService {

    HarcamaOnayResponse harcamaKarariVer(
            HarcamaOnayRequest request,
            String cuzdanAdresi
    );

    List<HarcamaOnayResponse> harcamaIdIleGetir(Long harcamaId);

    Page<HarcamaOnayResponse> onaylayanIdIleGetir(
            Long kullaniciId, Pageable pageable
    );

    Page<HarcamaOnayResponse> kararIleGetir(
            OnayKarari karar, Pageable pageable
    );

    List<HarcamaOnayResponse> harcamaVeKararIleGetir(
            Long harcamaId, OnayKarari karar
    );

    boolean kullaniciHarcamayiDegerlendirmisMi(
            Long harcamaId, Long kullaniciId
    );

    boolean kullaniciKarariVarMi(
            Long harcamaId, Long kullaniciId, OnayKarari karar
    );

    long harcamaKararSayisi(
            Long harcamaId, OnayKarari karar
    );

    Page<HarcamaOnayResponse> tarihAraligiIleGetir(
            LocalDateTime baslangic,
            LocalDateTime bitis,
            Pageable pageable
    );

    List<HarcamaOnayResponse> harcamaOnayGecmisiniGetir(
            Long harcamaId
    );

    Page<HarcamaOnayResponse> kullaniciOnayGecmisiniGetir(
            Long kullaniciId, Pageable pageable
    );
}
