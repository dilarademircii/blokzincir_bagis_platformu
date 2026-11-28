package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.response.DenetimKaydiResponse;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.DenetimKaydi;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.DenetimKaydiRepository;
import com.proje.blokzincirbagisplatformu.service.DenetimSorguService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@Transactional(readOnly = true)
public class DenetimSorguServiceImpl implements DenetimSorguService {

    private final DenetimKaydiRepository denetimRepository;
    private final CuzdanRepository cuzdanRepository;

    public DenetimSorguServiceImpl(
            DenetimKaydiRepository denetimRepository,
            CuzdanRepository cuzdanRepository) {
        this.denetimRepository = denetimRepository;
        this.cuzdanRepository = cuzdanRepository;
    }

    @Override
    public Page<DenetimKaydiResponse> filtrele(
            String cuzdanAdresi,
            LocalDateTime baslangic,
            LocalDateTime bitis,
            String islemTuru,
            Long kullaniciId,
            String varlikTuru,
            Long varlikId,
            Pageable pageable) {
        yetkiliKullaniciGetir(cuzdanAdresi);
        if (baslangic != null && bitis != null && baslangic.isAfter(bitis)) {
            throw new IllegalArgumentException(
                    "Başlangıç tarihi bitiş tarihinden sonra olamaz.");
        }
        return denetimRepository.filtrele(
                        baslangic,
                        bitis,
                        bosIseNull(islemTuru),
                        kullaniciId,
                        bosIseNull(varlikTuru),
                        varlikId,
                        pageable)
                .map(this::responseOlustur);
    }

    @Override
    public DenetimKaydiResponse detayGetir(
            String cuzdanAdresi, Long kayitId) {
        yetkiliKullaniciGetir(cuzdanAdresi);
        DenetimKaydi kayit = denetimRepository
                .denetimKaydiniDetayliGetir(kayitId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Denetim kaydı bulunamadı."));
        return responseOlustur(kayit);
    }

    private Kullanici yetkiliKullaniciGetir(String cuzdanAdresi) {
        if (cuzdanAdresi == null || cuzdanAdresi.isBlank()) {
            throw new AccessDeniedException("Giriş yapan cüzdan bulunamadı.");
        }
        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() -> new AccessDeniedException(
                        "Cüzdan doğrulanamadı."));
        Kullanici kullanici = cuzdan.getKullanici();
        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI
                || kullanici == null
                || kullanici.getHesapDurumu() != HesapDurumu.AKTIF
                || (kullanici.getRol() != KullaniciRol.DENETCI
                && kullanici.getRol() != KullaniciRol.SISTEM_YONETICISI)) {
            throw new AccessDeniedException(
                    "Denetim kayıtlarını görüntüleme yetkiniz bulunmamaktadır.");
        }
        return kullanici;
    }

    private DenetimKaydiResponse responseOlustur(DenetimKaydi kayit) {
        return new DenetimKaydiResponse(
                kayit.getId(),
                kayit.getKullanici() == null
                        ? null : kayit.getKullanici().getId(),
                kayit.getIslemTuru(),
                kayit.getVarlikTuru(),
                kayit.getVarlikId(),
                kayit.getIslemTarihi());
    }

    private String bosIseNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
