package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.response.RaporOzetResponse;
import com.proje.blokzincirbagisplatformu.dto.response.HarcamaRaporSatiri;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.BagisDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HarcamaDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.BagisRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.HarcamaRepository;
import com.proje.blokzincirbagisplatformu.repository.KampanyaRepository;
import com.proje.blokzincirbagisplatformu.service.RaporSorguService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class RaporSorguServiceImpl implements RaporSorguService {

    private final BagisRepository bagisRepository;
    private final HarcamaRepository harcamaRepository;
    private final CuzdanRepository cuzdanRepository;
    private final KampanyaRepository kampanyaRepository;

    public RaporSorguServiceImpl(
            BagisRepository bagisRepository,
            HarcamaRepository harcamaRepository,
            CuzdanRepository cuzdanRepository,
            KampanyaRepository kampanyaRepository) {
        this.bagisRepository = bagisRepository;
        this.harcamaRepository = harcamaRepository;
        this.cuzdanRepository = cuzdanRepository;
        this.kampanyaRepository = kampanyaRepository;
    }

    @Override
    public RaporOzetResponse ozetGetir(
            String cuzdanAdresi,
            Long kampanyaId,
            LocalDateTime baslangic,
            LocalDateTime bitis) {
        Kullanici user = yetkiliKullaniciGetir(cuzdanAdresi);
        if (baslangic != null && bitis != null && baslangic.isAfter(bitis)) {
            throw new IllegalArgumentException(
                    "Başlangıç tarihi bitiş tarihinden sonra olamaz.");
        }

        Long donorId = null;
        Long institutionId = null;
        if (user.getRol() == KullaniciRol.BAGISCI) {
            donorId = user.getId();
        } else if (user.getRol() == KullaniciRol.KURUM_YONETICISI) {
            if (user.getKurum() == null) {
                throw new AccessDeniedException(
                        "Kullanıcının bağlı olduğu kurum bulunamadı.");
            }
            institutionId = user.getKurum().getId();
        } else if (user.getRol() != KullaniciRol.SISTEM_YONETICISI) {
            throw new AccessDeniedException(
                    "Bu raporu görüntüleme yetkiniz bulunmamaktadır.");
        }

        if (kampanyaId != null && institutionId != null) {
            var campaign = kampanyaRepository
                    .kurumuylaBirlikteBul(kampanyaId)
                    .orElseThrow(() -> new AccessDeniedException(
                            "Kampanya bulunamadı veya erişiminiz yok."));
            if (campaign.getKurum() == null
                    || !institutionId.equals(campaign.getKurum().getId())) {
                throw new AccessDeniedException(
                        "Yalnızca kendi kurumunuzun kampanyalarının "
                                + "raporlarını görebilirsiniz.");
            }
        }

        List<HarcamaRaporSatiri> expenseRows =
                user.getRol() == KullaniciRol.BAGISCI
                        ? List.of()
                        : harcamaRepository.raporOzetiniGetir(
                                institutionId,
                                kampanyaId,
                                baslangic,
                                bitis,
                                HarcamaDurumu.GERCEKLESTI,
                                HarcamaDurumu.ONAYLANDI,
                                HarcamaDurumu.REDDEDILDI);

        return new RaporOzetResponse(
                baslangic,
                bitis,
                bagisRepository.raporOzetiniGetir(
                        donorId,
                        institutionId,
                        kampanyaId,
                        baslangic,
                        bitis,
                        BagisDurumu.BASARILI,
                        BagisDurumu.BASARISIZ,
                        BagisDurumu.IPTAL,
                        BagisDurumu.BEKLEMEDE),
                expenseRows);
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
                || kullanici.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new AccessDeniedException(
                    "Aktif ve doğrulanmış kullanıcı hesabı gereklidir.");
        }
        return kullanici;
    }
}
