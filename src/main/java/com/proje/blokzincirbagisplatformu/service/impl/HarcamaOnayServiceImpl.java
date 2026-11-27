
package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.request.HarcamaOnayRequest;
import com.proje.blokzincirbagisplatformu.dto.response.HarcamaOnayResponse;
import com.proje.blokzincirbagisplatformu.mapper.HarcamaOnayMapper;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Harcama;
import com.proje.blokzincirbagisplatformu.model.HarcamaOnay;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HarcamaDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.model.enums.OnayKarari;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.HarcamaOnayRepository;
import com.proje.blokzincirbagisplatformu.repository.HarcamaRepository;
import com.proje.blokzincirbagisplatformu.service.HarcamaOnayService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class HarcamaOnayServiceImpl implements HarcamaOnayService {

    private final HarcamaOnayRepository harcamaOnayRepository;
    private final HarcamaOnayMapper harcamaOnayMapper;
    private final HarcamaRepository harcamaRepository;
    private final CuzdanRepository cuzdanRepository;

    public HarcamaOnayServiceImpl(
            HarcamaOnayRepository harcamaOnayRepository,
            HarcamaOnayMapper harcamaOnayMapper,
            HarcamaRepository harcamaRepository,
            CuzdanRepository cuzdanRepository
    ) {
        this.harcamaOnayRepository = harcamaOnayRepository;
        this.harcamaOnayMapper = harcamaOnayMapper;
        this.harcamaRepository = harcamaRepository;
        this.cuzdanRepository = cuzdanRepository;
    }

    @Override
    public HarcamaOnayResponse harcamaKarariVer(
            HarcamaOnayRequest request,
            String cuzdanAdresi
    ) {
        if (cuzdanAdresi == null || cuzdanAdresi.isBlank()) {
            throw new IllegalArgumentException(
                    "Giriş yapan cüzdan adresi bulunamadı."
            );
        }

        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() ->
                        new IllegalArgumentException("Cüzdan bulunamadı.")
                );

        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI) {
            throw new IllegalArgumentException(
                    "Doğrulanmış bir cüzdan kullanmalısınız."
            );
        }

        Kullanici kullanici = cuzdan.getKullanici();

        if (kullanici == null
                || kullanici.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new IllegalArgumentException(
                    "Aktif kullanıcı hesabı gereklidir."
            );
        }

        KullaniciRol rol = kullanici.getRol();

        if (rol != KullaniciRol.KURUM_YONETICISI
                && rol != KullaniciRol.SISTEM_YONETICISI) {
            throw new IllegalArgumentException(
                    "Bu işlem için yetkiniz bulunmamaktadır."
            );
        }

        Harcama harcama = harcamaRepository
                .harcamayiKilitliGetir(request.harcamaId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Harcama bulunamadı.")
                );

        if (harcama.getDurum() != HarcamaDurumu.BEKLEMEDE) {
            throw new IllegalArgumentException(
                    "Bu harcama daha önce değerlendirilmiş."
            );
        }

        if (harcamaOnayRepository.existsByHarcama_Id(harcama.getId())) {
            throw new IllegalArgumentException(
                    "Bu harcama için daha önce karar kaydı oluşturulmuş."
            );
        }

        if (rol == KullaniciRol.KURUM_YONETICISI) {
            if (kullanici.getKurum() == null
                    || harcama.getKampanya() == null
                    || harcama.getKampanya().getKurum() == null
                    || !kullanici.getKurum().getId().equals(
                    harcama.getKampanya().getKurum().getId()
            )) {
                throw new IllegalArgumentException(
                        "Yalnızca kendi kurumunuza ait harcamaları değerlendirebilirsiniz."
                );
            }
        }

        HarcamaOnay onay = harcamaOnayMapper.requestToEntity(request);
        onay.setHarcama(harcama);
        onay.setOnaylayan(kullanici);

        if (request.karar() == OnayKarari.ONAYLANDI) {
            harcama.setDurum(HarcamaDurumu.ONAYLANDI);
        } else if (request.karar() == OnayKarari.REDDEDILDI) {
            harcama.setDurum(HarcamaDurumu.REDDEDILDI);
        } else {
            throw new IllegalArgumentException("Geçersiz karar.");
        }

        harcamaRepository.save(harcama);

        HarcamaOnay kaydedilen = harcamaOnayRepository.save(onay);

        return harcamaOnayMapper.entityToResponse(kaydedilen);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HarcamaOnayResponse> harcamaIdIleGetir(Long harcamaId) {
        return harcamaOnayRepository.findByHarcama_Id(harcamaId)
                .stream()
                .map(harcamaOnayMapper::entityToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<HarcamaOnayResponse> onaylayanIdIleGetir(
            Long kullaniciId, Pageable pageable
    ) {
        return harcamaOnayRepository
                .findByOnaylayan_Id(kullaniciId, pageable)
                .map(harcamaOnayMapper::entityToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<HarcamaOnayResponse> kararIleGetir(
            OnayKarari karar, Pageable pageable
    ) {
        return harcamaOnayRepository.findByKarar(karar, pageable)
                .map(harcamaOnayMapper::entityToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HarcamaOnayResponse> harcamaVeKararIleGetir(
            Long harcamaId, OnayKarari karar
    ) {
        return harcamaOnayRepository
                .findByHarcama_IdAndKarar(harcamaId, karar)
                .stream()
                .map(harcamaOnayMapper::entityToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean kullaniciHarcamayiDegerlendirmisMi(
            Long harcamaId, Long kullaniciId
    ) {
        return harcamaOnayRepository
                .existsByHarcama_IdAndOnaylayan_Id(harcamaId, kullaniciId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean kullaniciKarariVarMi(
            Long harcamaId, Long kullaniciId, OnayKarari karar
    ) {
        return harcamaOnayRepository
                .existsByHarcama_IdAndOnaylayan_IdAndKarar(
                        harcamaId, kullaniciId, karar
                );
    }

    @Override
    @Transactional(readOnly = true)
    public long harcamaKararSayisi(
            Long harcamaId, OnayKarari karar
    ) {
        return harcamaOnayRepository
                .countByHarcama_IdAndKarar(harcamaId, karar);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<HarcamaOnayResponse> tarihAraligiIleGetir(
            LocalDateTime baslangic,
            LocalDateTime bitis,
            Pageable pageable
    ) {
        return harcamaOnayRepository
                .findByOnayTarihiBetween(baslangic, bitis, pageable)
                .map(harcamaOnayMapper::entityToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HarcamaOnayResponse> harcamaOnayGecmisiniGetir(
            Long harcamaId
    ) {
        return harcamaOnayRepository
                .harcamaOnayGecmisiniGetir(harcamaId)
                .stream()
                .map(harcamaOnayMapper::entityToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<HarcamaOnayResponse> kullaniciOnayGecmisiniGetir(
            Long kullaniciId, Pageable pageable
    ) {
        return harcamaOnayRepository
                .kullaniciOnayGecmisiniGetir(kullaniciId, pageable)
                .map(harcamaOnayMapper::entityToResponse);
    }
}
