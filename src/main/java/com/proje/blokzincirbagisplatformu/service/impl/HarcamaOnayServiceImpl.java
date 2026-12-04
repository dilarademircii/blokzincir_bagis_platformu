
package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.request.HarcamaOnayRequest;
import com.proje.blokzincirbagisplatformu.dto.response.HarcamaOnayResponse;
import com.proje.blokzincirbagisplatformu.mapper.HarcamaOnayMapper;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Harcama;
import com.proje.blokzincirbagisplatformu.model.HarcamaOnay;
import com.proje.blokzincirbagisplatformu.model.HarcamaOnay;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HarcamaDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.model.enums.OnayKarari;
import com.proje.blokzincirbagisplatformu.model.enums.BildirimTuru;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.HarcamaOnayRepository;
import com.proje.blokzincirbagisplatformu.repository.HarcamaRepository;
import com.proje.blokzincirbagisplatformu.service.HarcamaOnayService;
import com.proje.blokzincirbagisplatformu.service.BildirimService;
import com.proje.blokzincirbagisplatformu.service.DenetimKaydiService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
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
    private final BildirimService bildirimService;
    private final DenetimKaydiService denetimKaydiService;

    public HarcamaOnayServiceImpl(
            HarcamaOnayRepository harcamaOnayRepository,
            HarcamaOnayMapper harcamaOnayMapper,
            HarcamaRepository harcamaRepository,
            CuzdanRepository cuzdanRepository,
            BildirimService bildirimService,
            DenetimKaydiService denetimKaydiService
    ) {
        this.harcamaOnayRepository = harcamaOnayRepository;
        this.harcamaOnayMapper = harcamaOnayMapper;
        this.harcamaRepository = harcamaRepository;
        this.cuzdanRepository = cuzdanRepository;
        this.bildirimService = bildirimService;
        this.denetimKaydiService = denetimKaydiService;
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

        if (harcama.getOlusturan() != null
                && kullanici.getId() != null
                && kullanici.getId().equals(
                        harcama.getOlusturan().getId())) {
            throw new AccessDeniedException(
                    "Harcamayı oluşturan kullanıcı kendi harcamasını onaylayamaz."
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
        denetimKaydiService.kayitOlustur(
                kullanici.getId(),
                request.karar() == OnayKarari.ONAYLANDI
                        ? "HARCAMA_ONAYLANDI" : "HARCAMA_REDDEDILDI",
                "Harcama",
                harcama.getId(),
                HarcamaDurumu.BEKLEMEDE.name(),
                harcama.getDurum().name(),
                null);
        bildirimService.bildirimOlusturBirKez(
                harcama.getOlusturan().getId(),
                request.karar() == OnayKarari.ONAYLANDI
                        ? "Harcama onaylandı" : "Harcama reddedildi",
                request.karar() == OnayKarari.ONAYLANDI
                        ? "Harcama talebiniz onaylandı."
                        : "Harcama talebiniz reddedildi.",
                BildirimTuru.HARCAMA,
                "HARCAMA_KARARI:" + harcama.getId());

        return harcamaOnayMapper.entityToResponse(kaydedilen);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HarcamaOnayResponse> harcamaIdIleGetir(Long harcamaId) {
        ReadAccess access = requireReadAccess();
        List<HarcamaOnay> onaylar = access.kurumId() == null
                ? harcamaOnayRepository.findByHarcama_Id(harcamaId)
                : harcamaOnayRepository
                        .findByHarcama_IdAndHarcama_Kampanya_Kurum_Id(
                                harcamaId,
                                access.kurumId()
                        );
        return onaylar
                .stream()
                .map(harcamaOnayMapper::entityToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<HarcamaOnayResponse> onaylayanIdIleGetir(
            Long kullaniciId, Pageable pageable
    ) {
        ReadAccess access = requireReadAccess();
        Page<HarcamaOnay> onaylar = access.kurumId() == null
                ? harcamaOnayRepository.findByOnaylayan_Id(
                        kullaniciId,
                        pageable
                )
                : harcamaOnayRepository
                        .findByOnaylayan_IdAndHarcama_Kampanya_Kurum_Id(
                                kullaniciId,
                                access.kurumId(),
                                pageable
                        );
        return onaylar
                .map(harcamaOnayMapper::entityToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<HarcamaOnayResponse> kararIleGetir(
            OnayKarari karar, Pageable pageable
    ) {
        ReadAccess access = requireReadAccess();
        Page<HarcamaOnay> onaylar = access.kurumId() == null
                ? harcamaOnayRepository.findByKarar(karar, pageable)
                : harcamaOnayRepository
                        .findByKararAndHarcama_Kampanya_Kurum_Id(
                                karar,
                                access.kurumId(),
                                pageable
                        );
        return onaylar
                .map(harcamaOnayMapper::entityToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HarcamaOnayResponse> harcamaVeKararIleGetir(
            Long harcamaId, OnayKarari karar
    ) {
        ReadAccess access = requireReadAccess();
        List<HarcamaOnay> onaylar = access.kurumId() == null
                ? harcamaOnayRepository.findByHarcama_IdAndKarar(
                        harcamaId,
                        karar
                )
                : harcamaOnayRepository
                        .findByHarcama_IdAndKararAndHarcama_Kampanya_Kurum_Id(
                                harcamaId,
                                karar,
                                access.kurumId()
                        );
        return onaylar
                .stream()
                .map(harcamaOnayMapper::entityToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean kullaniciHarcamayiDegerlendirmisMi(
            Long harcamaId, Long kullaniciId
    ) {
        ReadAccess access = requireReadAccess();
        return access.kurumId() == null
                ? harcamaOnayRepository
                        .existsByHarcama_IdAndOnaylayan_Id(harcamaId, kullaniciId)
                : harcamaOnayRepository
                        .existsByHarcama_IdAndOnaylayan_IdAndHarcama_Kampanya_Kurum_Id(
                                harcamaId,
                                kullaniciId,
                                access.kurumId()
                        );
    }

    @Override
    @Transactional(readOnly = true)
    public boolean kullaniciKarariVarMi(
            Long harcamaId, Long kullaniciId, OnayKarari karar
    ) {
        ReadAccess access = requireReadAccess();
        return access.kurumId() == null
                ? harcamaOnayRepository
                        .existsByHarcama_IdAndOnaylayan_IdAndKarar(
                                harcamaId,
                                kullaniciId,
                                karar
                        )
                : harcamaOnayRepository
                        .existsByHarcama_IdAndOnaylayan_IdAndKararAndHarcama_Kampanya_Kurum_Id(
                                harcamaId,
                                kullaniciId,
                                karar,
                                access.kurumId()
                        );
    }

    @Override
    @Transactional(readOnly = true)
    public long harcamaKararSayisi(
            Long harcamaId, OnayKarari karar
    ) {
        ReadAccess access = requireReadAccess();
        return access.kurumId() == null
                ? harcamaOnayRepository
                        .countByHarcama_IdAndKarar(harcamaId, karar)
                : harcamaOnayRepository
                        .countByHarcama_IdAndKararAndHarcama_Kampanya_Kurum_Id(
                                harcamaId,
                                karar,
                                access.kurumId()
                        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<HarcamaOnayResponse> tarihAraligiIleGetir(
            LocalDateTime baslangic,
            LocalDateTime bitis,
            Pageable pageable
    ) {
        ReadAccess access = requireReadAccess();
        Page<HarcamaOnay> onaylar = access.kurumId() == null
                ? harcamaOnayRepository.findByOnayTarihiBetween(
                        baslangic,
                        bitis,
                        pageable
                )
                : harcamaOnayRepository
                        .findByOnayTarihiBetweenAndHarcama_Kampanya_Kurum_Id(
                                baslangic,
                                bitis,
                                access.kurumId(),
                                pageable
                        );
        return onaylar
                .map(harcamaOnayMapper::entityToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HarcamaOnayResponse> harcamaOnayGecmisiniGetir(
            Long harcamaId
    ) {
        ReadAccess access = requireReadAccess();
        List<HarcamaOnay> onaylar = access.kurumId() == null
                ? harcamaOnayRepository.harcamaOnayGecmisiniGetir(harcamaId)
                : harcamaOnayRepository.harcamaOnayGecmisiniKurumIcinGetir(
                        harcamaId,
                        access.kurumId()
                );
        return onaylar
                .stream()
                .map(harcamaOnayMapper::entityToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<HarcamaOnayResponse> kullaniciOnayGecmisiniGetir(
            Long kullaniciId, Pageable pageable
    ) {
        ReadAccess access = requireReadAccess();
        Page<HarcamaOnay> onaylar = access.kurumId() == null
                ? harcamaOnayRepository.kullaniciOnayGecmisiniGetir(
                        kullaniciId,
                        pageable
                )
                : harcamaOnayRepository.kullaniciOnayGecmisiniKurumIcinGetir(
                        kullaniciId,
                        access.kurumId(),
                        pageable
                );
        return onaylar
                .map(harcamaOnayMapper::entityToResponse);
    }

    private ReadAccess requireReadAccess() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof String walletAddress)
                || walletAddress.isBlank()) {
            throw new AccessDeniedException(
                    "Kimliği doğrulanmış cüzdan gereklidir."
            );
        }

        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(walletAddress)
                .orElseThrow(() -> new AccessDeniedException(
                        "Giriş yapan cüzdan sistemde bulunamadı."
                ));
        Kullanici kullanici = cuzdan.getKullanici();
        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI
                || kullanici == null
                || kullanici.getHesapDurumu() != HesapDurumu.AKTIF
                || kullanici.getRol() == null) {
            throw new AccessDeniedException(
                    "Harcama onay kayıtlarını görüntüleme yetkiniz bulunmamaktadır."
            );
        }

        if (kullanici.getRol() == KullaniciRol.SISTEM_YONETICISI
                || kullanici.getRol() == KullaniciRol.DENETCI) {
            return new ReadAccess(null);
        }
        if (kullanici.getRol() == KullaniciRol.KURUM_YONETICISI
                && kullanici.getKurum() != null
                && kullanici.getKurum().getId() != null) {
            return new ReadAccess(kullanici.getKurum().getId());
        }
        throw new AccessDeniedException(
                "Harcama onay kayitlarini goruntuleme yetkiniz bulunmamaktadir."
        );
    }

    private record ReadAccess(Long kurumId) {}
}
