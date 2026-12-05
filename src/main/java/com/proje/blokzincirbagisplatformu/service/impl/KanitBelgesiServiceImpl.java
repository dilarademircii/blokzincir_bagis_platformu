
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
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class KanitBelgesiServiceImpl
        extends TemelServiceImpl<KanitBelgesi>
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

    // 1. Kanıt belgesi yükle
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

        if (request == null
                || request.harcamaId() == null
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

        // Kurum yöneticisi yalnızca kendi kurumunun
        // harcamalarına belge yükleyebilir.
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
            if (!TransactionSynchronizationManager.isSynchronizationActive()) {
                kanitBelgesiDosyaService.dosyaSil(
                        kaydedilenDosya.dosyaYolu()
                );

                throw new IllegalStateException(
                        "Dosya yükleme işlemi için transaction aktif değil."
                );
            }

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCompletion(int status) {
                            if (status != TransactionSynchronization.STATUS_COMMITTED) {
                                try {
                                    kanitBelgesiDosyaService.dosyaSil(
                                            kaydedilenDosya.dosyaYolu()
                                    );
                                } catch (RuntimeException e) {
                                    // Temizlik hatası ana transaction sonucunu değiştirmemeli.
                                }
                            }
                        }
                    }
            );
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

    // 2. Dosya hash'i kayıtlı mı?
    @Override
    @Transactional(readOnly = true)
    public boolean dosyaHashKayitliMi(String dosyaHash) {
        return kanitBelgesiRepository.existsByDosyaHash(dosyaHash);
    }

    // 3. Hash üzerinden belgeleri getir
    @Override
    @Transactional(readOnly = true)
    public List<KanitBelgesiResponse> dosyaHashIleGetir(
            String dosyaHash
    ) {
        return kanitBelgesiRepository.findByDosyaHash(dosyaHash)
                .stream()
                .map(kanitBelgesiMapper::entityToResponse)
                .toList();
    }

    // 4. Harcamaya ait belgeleri getir
    @Override
    @Transactional(readOnly = true)
    public List<KanitBelgesiResponse> harcamaIdIleGetir(
            Long harcamaId
    ) {
        return kanitBelgesiRepository.findByHarcama_Id(harcamaId)
                .stream()
                .map(kanitBelgesiMapper::entityToResponse)
                .toList();
    }

    // 5. Yükleyen kullanıcıya göre sayfalı listele
    @Override
    @Transactional(readOnly = true)
    public Page<KanitBelgesiResponse> yukleyenIdIleGetir(
            Long kullaniciId,
            Pageable pageable
    ) {
        return kanitBelgesiRepository.findByYukleyen_Id(
                kullaniciId,
                pageable
        ).map(kanitBelgesiMapper::entityToResponse);
    }

    // 6. Belge türüne göre sayfalı listele
    @Override
    @Transactional(readOnly = true)
    public Page<KanitBelgesiResponse> belgeTuruIleGetir(
            BelgeTuru belgeTuru,
            Pageable pageable
    ) {
        return kanitBelgesiRepository.findByBelgeTuru(
                belgeTuru,
                pageable
        ).map(kanitBelgesiMapper::entityToResponse);
    }

    // 7. Harcama ve belge türüne göre listele
    @Override
    @Transactional(readOnly = true)
    public List<KanitBelgesiResponse> harcamaVeBelgeTuruIleGetir(
            Long harcamaId,
            BelgeTuru belgeTuru
    ) {
        return kanitBelgesiRepository.findByHarcama_IdAndBelgeTuru(
                        harcamaId,
                        belgeTuru
                ).stream()
                .map(kanitBelgesiMapper::entityToResponse)
                .toList();
    }

    // 8. Yüklenme tarihi aralığına göre listele
    @Override
    @Transactional(readOnly = true)
    public Page<KanitBelgesiResponse> tarihAraligiIleGetir(
            LocalDateTime baslangic,
            LocalDateTime bitis,
            Pageable pageable
    ) {
        return kanitBelgesiRepository.findByYuklenmeTarihiBetween(
                baslangic,
                bitis,
                pageable
        ).map(kanitBelgesiMapper::entityToResponse);
    }

    // 9. Harcamanın kanıt belgesi var mı?
    @Override
    @Transactional(readOnly = true)
    public boolean harcamaBelgesiVarMi(Long harcamaId) {
        return kanitBelgesiRepository.existsByHarcama_Id(harcamaId);
    }

    // 10. Belge detayını getir
    @Override
    @Transactional(readOnly = true)
    public Optional<KanitBelgesiResponse> detayliGetir(Long belgeId) {
        return kanitBelgesiRepository.belgeDetayiniGetir(belgeId)
                .map(kanitBelgesiMapper::entityToResponse);
    }

    // 11. Kullanıcı belirli harcamaya belge yüklemiş mi?
    @Override
    @Transactional(readOnly = true)
    public boolean kullaniciHarcamaBelgesiVarMi(
            Long harcamaId,
            Long kullaniciId
    ) {
        return kanitBelgesiRepository
                .existsByHarcama_IdAndYukleyen_Id(
                        harcamaId,
                        kullaniciId
                );
    }

    // 12. Harcamaya yüklenen belge sayısı
    @Override
    @Transactional(readOnly = true)
    public long harcamaBelgeSayisi(Long harcamaId) {
        return kanitBelgesiRepository.countByHarcama_Id(harcamaId);
    }

    // 13. Kanıt belgesi dosyasını indir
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

        // Kurum yöneticisi yalnızca kendi kurumunun
        // harcamalarına ait belgeleri indirebilir.
        if (rol == KullaniciRol.KURUM_YONETICISI) {

            if (kullanici.getKurum() == null
                    || belge.getHarcama() == null
                    || belge.getHarcama().getKampanya() == null
                    || belge.getHarcama().getKampanya().getKurum() == null
                    || !kullanici.getKurum().getId().equals(
                    belge.getHarcama()
                            .getKampanya()
                            .getKurum()
                            .getId()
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
