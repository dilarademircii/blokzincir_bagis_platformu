
package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.request.KanitBelgesiRequest;
import com.proje.blokzincirbagisplatformu.dto.response.KanitBelgesiResponse;
import com.proje.blokzincirbagisplatformu.mapper.KanitBelgesiMapper;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Harcama;
import com.proje.blokzincirbagisplatformu.model.KanitBelgesi;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.BelgeTuru;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.HarcamaRepository;
import com.proje.blokzincirbagisplatformu.repository.KanitBelgesiRepository;
import com.proje.blokzincirbagisplatformu.service.KanitBelgesiDosyaService;
import com.proje.blokzincirbagisplatformu.service.KanitBelgesiService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class KanitBelgesiServiceImpl extends TemelServiceImpl<KanitBelgesi>
        implements KanitBelgesiService {

    private final KanitBelgesiRepository kanitBelgesiRepository;
    private final KanitBelgesiDosyaService kanitBelgesiDosyaService;
    private final KanitBelgesiMapper kanitBelgesiMapper;
    private final HarcamaRepository harcamaRepository;
    private final CuzdanRepository cuzdanRepository;

    public KanitBelgesiServiceImpl(
            KanitBelgesiRepository kanitBelgesiRepository,
            KanitBelgesiDosyaService kanitBelgesiDosyaService,
            KanitBelgesiMapper kanitBelgesiMapper,
            HarcamaRepository harcamaRepository,
            CuzdanRepository cuzdanRepository
    ) {
        super(kanitBelgesiRepository);
        this.kanitBelgesiRepository = kanitBelgesiRepository;
        this.kanitBelgesiDosyaService = kanitBelgesiDosyaService;
        this.kanitBelgesiMapper = kanitBelgesiMapper;
        this.harcamaRepository = harcamaRepository;
        this.cuzdanRepository = cuzdanRepository;
    }

    @Override
    public KanitBelgesiResponse belgeYukle(
            MultipartFile dosya,
            KanitBelgesiRequest request,
            String cuzdanAdresi
    ) {
        if (cuzdanAdresi == null || cuzdanAdresi.isBlank()) {
            throw new IllegalArgumentException(
                    "Giriş yapan cüzdan adresi bulunamadı."
            );
        }

        if (request == null || request.harcamaId() == null
                || request.belgeTuru() == null) {
            throw new IllegalArgumentException(
                    "Harcama ve belge türü bilgileri zorunludur."
            );
        }

        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Cüzdan bulunamadı."
                ));

        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI) {
            throw new IllegalArgumentException(
                    "Belge yüklemek için cüzdan doğrulanmış olmalıdır."
            );
        }

        Kullanici kullanici = cuzdan.getKullanici();

        if (kullanici == null
                || kullanici.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new IllegalArgumentException(
                    "Aktif kullanıcı hesabı bulunamadı."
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
                .harcamaDetayiniGetir(request.harcamaId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Harcama bulunamadı."
                ));

        if (rol == KullaniciRol.KURUM_YONETICISI) {

            if (kullanici.getKurum() == null
                    || harcama.getKampanya() == null
                    || harcama.getKampanya().getKurum() == null
                    || !kullanici.getKurum().getId().equals(
                    harcama.getKampanya().getKurum().getId()
            )) {
                throw new IllegalArgumentException(
                        "Yalnızca kendi kurumunuza ait harcamalara "
                                + "belge yükleyebilirsiniz."
                );
            }
        }

        KanitBelgesiDosyaService.KaydedilenDosya kaydedilenDosya =
                kanitBelgesiDosyaService.dosyaKaydet(dosya);

        try {
            if (dosyaHashKayitliMi(kaydedilenDosya.dosyaHash())) {
                throw new IllegalArgumentException(
                        "Bu dosya daha önce sisteme yüklenmiş."
                );
            }

            KanitBelgesi kanitBelgesi =
                    kanitBelgesiMapper.requestToEntity(request);

            kanitBelgesi.setDosyaAdi(kaydedilenDosya.dosyaAdi());
            kanitBelgesi.setDosyaYolu(kaydedilenDosya.dosyaYolu());
            kanitBelgesi.setDosyaHash(kaydedilenDosya.dosyaHash());
            kanitBelgesi.setHarcama(harcama);
            kanitBelgesi.setYukleyen(kullanici);

            KanitBelgesi kaydedilenBelge =
                    kanitBelgesiRepository.save(kanitBelgesi);

            return kanitBelgesiMapper.entityToResponse(kaydedilenBelge);

        } catch (RuntimeException e) {
            try {
                kanitBelgesiDosyaService.dosyaSil(
                        kaydedilenDosya.dosyaYolu()
                );
            } catch (RuntimeException silmeHatasi) {
                e.addSuppressed(silmeHatasi);
            }

            throw e;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean dosyaHashKayitliMi(String dosyaHash) {
        return kanitBelgesiRepository.existsByDosyaHash(dosyaHash);
    }

    @Override
    @Transactional(readOnly = true)
    public List<KanitBelgesi> dosyaHashIleGetir(String dosyaHash) {
        return kanitBelgesiRepository.findByDosyaHash(dosyaHash);
    }

    @Override
    @Transactional(readOnly = true)
    public List<KanitBelgesi> harcamaIdIleGetir(Long harcamaId) {
        return kanitBelgesiRepository.findByHarcama_Id(harcamaId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<KanitBelgesi> yukleyenIdIleGetir(
            Long kullaniciId,
            Pageable pageable
    ) {
        return kanitBelgesiRepository.findByYukleyen_Id(
                kullaniciId, pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<KanitBelgesi> belgeTuruIleGetir(
            BelgeTuru belgeTuru,
            Pageable pageable
    ) {
        return kanitBelgesiRepository.findByBelgeTuru(
                belgeTuru, pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<KanitBelgesi> harcamaVeBelgeTuruIleGetir(
            Long harcamaId,
            BelgeTuru belgeTuru
    ) {
        return kanitBelgesiRepository.findByHarcama_IdAndBelgeTuru(
                harcamaId, belgeTuru
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<KanitBelgesi> tarihAraligiIleGetir(
            LocalDateTime baslangic,
            LocalDateTime bitis,
            Pageable pageable
    ) {
        return kanitBelgesiRepository.findByYuklenmeTarihiBetween(
                baslangic, bitis, pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public boolean harcamaBelgesiVarMi(Long harcamaId) {
        return kanitBelgesiRepository.existsByHarcama_Id(harcamaId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<KanitBelgesi> detayliGetir(Long belgeId) {
        return kanitBelgesiRepository.belgeDetayiniGetir(belgeId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean kullaniciHarcamaBelgesiVarMi(
            Long harcamaId,
            Long kullaniciId
    ) {
        return kanitBelgesiRepository
                .existsByHarcama_IdAndYukleyen_Id(
                        harcamaId, kullaniciId
                );
    }

    @Override
    @Transactional(readOnly = true)
    public long harcamaBelgeSayisi(Long harcamaId) {
        return kanitBelgesiRepository.countByHarcama_Id(harcamaId);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] belgeDosyasiniIndir(
            Long belgeId,
            String cuzdanAdresi
    ) {
        if (cuzdanAdresi == null || cuzdanAdresi.isBlank()) {
            throw new IllegalArgumentException(
                    "Giriş yapan cüzdan adresi bulunamadı."
            );
        }

        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Cüzdan bulunamadı."
                ));

        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI) {
            throw new IllegalArgumentException(
                    "Belge indirmek için cüzdan doğrulanmış olmalıdır."
            );
        }

        Kullanici kullanici = cuzdan.getKullanici();

        if (kullanici == null
                || kullanici.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new IllegalArgumentException(
                    "Aktif kullanıcı hesabı bulunamadı."
            );
        }

        KanitBelgesi belge = kanitBelgesiRepository
                .belgeDetayiniGetir(belgeId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Kanıt belgesi bulunamadı."
                ));

        KullaniciRol rol = kullanici.getRol();

        if (rol != KullaniciRol.KURUM_YONETICISI
                && rol != KullaniciRol.SISTEM_YONETICISI
                && rol != KullaniciRol.DENETCI) {
            throw new IllegalArgumentException(
                    "Bu belgeyi indirmek için yetkiniz bulunmamaktadır."
            );
        }

        if (rol == KullaniciRol.KURUM_YONETICISI) {

            if (kullanici.getKurum() == null
                    || belge.getHarcama() == null
                    || belge.getHarcama().getKampanya() == null
                    || belge.getHarcama().getKampanya().getKurum() == null
                    || !kullanici.getKurum().getId().equals(
                    belge.getHarcama().getKampanya()
                            .getKurum().getId()
            )) {
                throw new IllegalArgumentException(
                        "Yalnızca kendi kurumunuza ait belgeleri "
                                + "indirebilirsiniz."
                );
            }
        }

        return kanitBelgesiDosyaService.dosyaOku(
                belge.getDosyaYolu()
        );
    }
}
