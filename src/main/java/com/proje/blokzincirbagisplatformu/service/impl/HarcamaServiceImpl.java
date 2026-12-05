
package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.request.HarcamaRequest;
import com.proje.blokzincirbagisplatformu.exception.EntityNotFoundException;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Harcama;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.Tedarikci;
import com.proje.blokzincirbagisplatformu.model.enums.BildirimTuru;
import com.proje.blokzincirbagisplatformu.model.enums.BagisDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemTuru;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HarcamaDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KampanyaDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.mapper.HarcamaMapper;
import com.proje.blokzincirbagisplatformu.repository.BagisRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.HarcamaRepository;
import com.proje.blokzincirbagisplatformu.repository.KanitBelgesiRepository;
import com.proje.blokzincirbagisplatformu.repository.KampanyaRepository;
import com.proje.blokzincirbagisplatformu.repository.TedarikciRepository;
import com.proje.blokzincirbagisplatformu.service.HarcamaService;
import com.proje.blokzincirbagisplatformu.service.BildirimService;
import com.proje.blokzincirbagisplatformu.service.DenetimKaydiService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@Transactional
public class HarcamaServiceImpl extends TemelServiceImpl<Harcama>
        implements HarcamaService {

    private final HarcamaRepository harcamaRepository;
    private final CuzdanRepository cuzdanRepository;
    private final KampanyaRepository kampanyaRepository;
    private final TedarikciRepository tedarikciRepository;
    private final BagisRepository bagisRepository;
    private final BlockchainIslemRepository blockchainIslemRepository;
    private final HarcamaMapper harcamaMapper;
    private final KanitBelgesiRepository kanitBelgesiRepository;
    private final BildirimService bildirimService;
    private final DenetimKaydiService denetimKaydiService;

    public HarcamaServiceImpl(
            HarcamaRepository harcamaRepository,
            CuzdanRepository cuzdanRepository,
            KampanyaRepository kampanyaRepository,
            TedarikciRepository tedarikciRepository,
            BagisRepository bagisRepository,
            BlockchainIslemRepository blockchainIslemRepository,
            HarcamaMapper harcamaMapper,
            KanitBelgesiRepository kanitBelgesiRepository,
            BildirimService bildirimService,
            DenetimKaydiService denetimKaydiService
    ) {
        super(harcamaRepository);

        this.harcamaRepository = harcamaRepository;
        this.cuzdanRepository = cuzdanRepository;
        this.kampanyaRepository = kampanyaRepository;
        this.tedarikciRepository = tedarikciRepository;
        this.bagisRepository = bagisRepository;
        this.blockchainIslemRepository = blockchainIslemRepository;
        this.harcamaMapper = harcamaMapper;
        this.kanitBelgesiRepository = kanitBelgesiRepository;
        this.bildirimService = bildirimService;
        this.denetimKaydiService = denetimKaydiService;
    }

    @Override
    public Harcama harcamaOlustur(
            HarcamaRequest request,
            String cuzdanAdresi
    ) {

        // 1. JWT ile gelen cüzdan adresini bul.
        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Cüzdan bulunamadı."
                        )
                );

        // 2. Cüzdanın doğrulanmış olduğunu kontrol et.
        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI) {
            throw new IllegalArgumentException(
                    "Harcama oluşturmak için doğrulanmış cüzdan gereklidir."
            );
        }

        // 3. Kampanyayı yarış koşullarına karşı satır kilitleyerek bul.
        Kampanya kampanya = kampanyaRepository
                .findByIdWithLock(request.kampanyaId())
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Kampanya",
                                request.kampanyaId()
                        )
                );

        // 3.1. Para birimi kontrolü: Harcama para birimi kampanya ile uyuşmalıdır.
        if (request.paraBirimi() != null && !request.paraBirimi().isBlank()
                && !request.paraBirimi().equalsIgnoreCase(kampanya.getParaBirimi())) {
            throw new IllegalArgumentException(
                    "Harcama para birimi (" + request.paraBirimi() + ") kampanya para birimiyle (" + kampanya.getParaBirimi() + ") aynı olmalıdır."
            );
        }

        // 4. Kampanyanın aktif olup olmadığını kontrol et.
        if (kampanya.getDurum() != KampanyaDurumu.AKTIF) {
            throw new IllegalArgumentException(
                    "Yalnızca aktif kampanyalar için harcama oluşturulabilir."
            );
        }

        // 4.1. Kurum yetki kontrolü: Yalnızca kampanyanın sahibi olan kurumun yöneticisi veya Sistem Yöneticisi harcama açabilir
        var olusturanKullanici = cuzdan.getKullanici();
        if (olusturanKullanici == null || olusturanKullanici.getHesapDurumu() != com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu.AKTIF) {
            throw new IllegalArgumentException("Aktif kullanıcı hesabı bulunamadı.");
        }

        if (olusturanKullanici.getRol() != com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol.SISTEM_YONETICISI) {
            if (olusturanKullanici.getRol() != com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol.KURUM_YONETICISI) {
                throw new IllegalArgumentException("Harcama oluşturmak için kurum yöneticisi yetkisi gereklidir.");
            }
            if (olusturanKullanici.getKurum() == null
                    || kampanya.getKurum() == null
                    || !olusturanKullanici.getKurum().getId().equals(kampanya.getKurum().getId())) {
                throw new IllegalArgumentException("Yalnızca kendi kurumunuza ait kampanyalar için harcama oluşturabilirsiniz.");
            }
        }

        // 4.2. Kampanya kullanılabilir bakiye kontrolü (Bütçe aşımını engelleme)
        BigDecimal toplananBagis = bagisRepository.kampanyaBagisTutariGetir(
                kampanya.getId(),
                BagisDurumu.BASARILI
        );
        if (toplananBagis == null) {
            toplananBagis = BigDecimal.ZERO;
        }

        BigDecimal onaylananHarcamalar = harcamaRepository.kampanyaToplamHarcamaTutari(
                kampanya.getId(),
                HarcamaDurumu.ONAYLANDI,
                kampanya.getParaBirimi()
        );
        if (onaylananHarcamalar == null) {
            onaylananHarcamalar = BigDecimal.ZERO;
        }

        BigDecimal gerceklesenHarcamalar = harcamaRepository.kampanyaToplamHarcamaTutari(
                kampanya.getId(),
                HarcamaDurumu.GERCEKLESTI,
                kampanya.getParaBirimi()
        );
        if (gerceklesenHarcamalar == null) {
            gerceklesenHarcamalar = BigDecimal.ZERO;
        }

        BigDecimal bekleyenHarcamalar = harcamaRepository.kampanyaToplamHarcamaTutari(
                kampanya.getId(),
                HarcamaDurumu.BEKLEMEDE,
                kampanya.getParaBirimi()
        );
        if (bekleyenHarcamalar == null) {
            bekleyenHarcamalar = BigDecimal.ZERO;
        }

        BigDecimal toplamBaglanmisHarcamalar = onaylananHarcamalar
                .add(gerceklesenHarcamalar)
                .add(bekleyenHarcamalar);

        BigDecimal kalanBakiye = toplananBagis.subtract(toplamBaglanmisHarcamalar);
        if (kalanBakiye.compareTo(BigDecimal.ZERO) < 0) {
            kalanBakiye = BigDecimal.ZERO;
        }

        if (request.tutar().compareTo(kalanBakiye) > 0) {
            throw new IllegalArgumentException(
                    "Yetersiz kampanya bütçesi! Talep edilen tutar: " + request.tutar()
                            + " " + kampanya.getParaBirimi() + ", kalan kullanılabilir bakiye: "
                            + kalanBakiye + " " + kampanya.getParaBirimi()
            );
        }

        // 5. Kampanyanın başlangıç ve bitiş tarihlerini kontrol et.
        LocalDateTime simdi = LocalDateTime.now();

        if (kampanya.getBaslangicTarihi() != null
                && simdi.isBefore(kampanya.getBaslangicTarihi())) {
            throw new IllegalArgumentException(
                    "Kampanya henüz başlamadığı için harcama oluşturulamaz."
            );
        }

        if (kampanya.getBitisTarihi() != null
                && simdi.isAfter(kampanya.getBitisTarihi())) {
            throw new IllegalArgumentException(
                    "Kampanya süresi sona erdiği için harcama oluşturulamaz."
            );
        }

        // 6. Tedarikçiyi bul.
        Tedarikci tedarikci = tedarikciRepository
                .findById(request.tedarikciId())
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Tedarikçi",
                                request.tedarikciId()
                        )
                );

        // 7. Tedarikçinin aktif olup olmadığını kontrol et.
        if (!Boolean.TRUE.equals(tedarikci.getAktif())) {
            throw new IllegalArgumentException(
                    "Pasif tedarikçiler için harcama oluşturulamaz."
            );
        }
        if (olusturanKullanici.getRol()
                == KullaniciRol.KURUM_YONETICISI
                && tedarikci.getKurum() != null
                && !olusturanKullanici.getKurum().getId().equals(
                tedarikci.getKurum().getId())) {
            throw new AccessDeniedException(
                    "Başka bir kuruma ait tedarikçiyi kullanamazsınız.");
        }

        // 8. Request verilerini Harcama entity'sine dönüştür.
        Harcama harcama = harcamaMapper.requestToEntity(request);

        // 9. Entity ilişkilerini kur.
        harcama.setKampanya(kampanya);
        harcama.setTedarikci(tedarikci);
        harcama.setOlusturan(cuzdan.getKullanici());

        // 10. Başlangıç durumunu belirle.
        harcama.setDurum(HarcamaDurumu.BEKLEMEDE);

        // 11. Harcamayı veritabanına kaydet.
        Harcama kaydedilenHarcama = harcamaRepository.save(harcama);
        denetimKaydiService.kayitOlustur(
                olusturanKullanici.getId(),
                "HARCAMA_OLUSTURULDU",
                "Harcama",
                kaydedilenHarcama.getId(),
                null,
                HarcamaDurumu.BEKLEMEDE.name(),
                null);
        bildirimService.bildirimOlusturBirKez(
                olusturanKullanici.getId(),
                "Harcama incelemeye alındı",
                "Harcama talebiniz oluşturuldu ve inceleme bekliyor.",
                BildirimTuru.HARCAMA,
                "HARCAMA_OLUSTURULDU:"
                        + kaydedilenHarcama.getId());

        // 12. Kaydedilen harcamayı ilişkileriyle birlikte tekrar getir.
        return harcamaRepository.harcamaDetayiniGetir(
                kaydedilenHarcama.getId()
        ).orElseThrow(() ->
                new EntityNotFoundException(
                        "Harcama",
                        kaydedilenHarcama.getId()
                )
        );
    }

    @Override
    public Harcama gerceklesmisOlarakIsaretle(
            Long harcamaId,
            String cuzdanAdresi) {
        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() -> new AccessDeniedException(
                        "Giriş yapan cüzdan bulunamadı."));
        Kullanici operator = cuzdan.getKullanici();
        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI
                || operator == null
                || operator.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new AccessDeniedException(
                    "Aktif ve doğrulanmış kullanıcı hesabı gereklidir.");
        }

        Harcama harcama = harcamaRepository.harcamayiKilitliGetir(harcamaId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Harcama", harcamaId));
        if (operator.getRol() == KullaniciRol.KURUM_YONETICISI) {
            if (operator.getKurum() == null
                    || !operator.getKurum().getId().equals(
                    harcama.getKampanya().getKurum().getId())) {
                throw new AccessDeniedException(
                        "Yalnızca kendi kurumunuzun harcamasını güncelleyebilirsiniz.");
            }
        } else if (operator.getRol() != KullaniciRol.SISTEM_YONETICISI) {
            throw new AccessDeniedException(
                    "Harcama gerçekleşme durumu güncelleme yetkiniz yok.");
        }
        if (harcama.getDurum() != HarcamaDurumu.ONAYLANDI) {
            throw new IllegalArgumentException(
                    "Yalnızca onaylanmış harcama gerçekleşti olarak işaretlenebilir.");
        }
        if (!blockchainIslemRepository
                .existsByHarcama_IdAndIslemTuruAndDurum(
                        harcamaId,
                        BlockchainIslemTuru.HARCAMA,
                        BlockchainIslemDurumu.ONAYLANDI)) {
            throw new IllegalArgumentException(
                    "A confirmed ExpenseRecorded event is required before marking this expense complete.");
        }
        if (!kanitBelgesiRepository.existsByHarcama_Id(harcamaId)) {
            throw new IllegalArgumentException(
                    "Gerçekleşme kanıtı yüklenmeden harcama tamamlanamaz.");
        }

        harcama.setDurum(HarcamaDurumu.GERCEKLESTI);
        harcama.setGerceklesmeTarihi(LocalDateTime.now());
        harcamaRepository.save(harcama);
        denetimKaydiService.kayitOlustur(
                operator.getId(),
                "HARCAMA_GERCEKLESTI_OLARAK_ISARETLENDI",
                "Harcama",
                harcamaId,
                HarcamaDurumu.ONAYLANDI.name(),
                HarcamaDurumu.GERCEKLESTI.name(),
                null);
        bildirimService.bildirimOlusturBirKez(
                harcama.getOlusturan().getId(),
                "Harcama gerçekleşti",
                "Harcama gerçekleşti olarak işaretlendi ve gerçekleşme kanıtı eklendi.",
                BildirimTuru.HARCAMA,
                "HARCAMA_GERCEKLESTI:" + harcamaId);
        return harcamaRepository.harcamaDetayiniGetir(harcamaId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Harcama", harcamaId));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Harcama> kampanyaIdIleGetir(
            Long kampanyaId,
            Pageable pageable,
            String cuzdanAdresi
    ) {
        kampanyaIcinOkumaYetkisiniDogrula(kampanyaId, cuzdanAdresi);
        return harcamaRepository.findByKampanya_Id(
                kampanyaId,
                pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Harcama> olusturanIdIleGetir(
            Long kullaniciId,
            Pageable pageable
    ) {
        return harcamaRepository.findByOlusturan_Id(
                kullaniciId,
                pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Harcama> tedarikciIdIleGetir(
            Long tedarikciId,
            Pageable pageable
    ) {
        return harcamaRepository.findByTedarikci_Id(
                tedarikciId,
                pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Harcama> durumaGoreGetir(
            HarcamaDurumu durum,
            Pageable pageable
    ) {
        return harcamaRepository.findByDurum(
                durum,
                pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Harcama> kampanyaVeDurumaGoreGetir(
            Long kampanyaId,
            HarcamaDurumu durum,
            Pageable pageable,
            String cuzdanAdresi
    ) {
        kampanyaIcinOkumaYetkisiniDogrula(kampanyaId, cuzdanAdresi);
        return harcamaRepository.findByKampanya_IdAndDurum(
                kampanyaId,
                durum,
                pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Harcama> tutarinUzerindekiler(
            BigDecimal tutar,
            Pageable pageable
    ) {
        return harcamaRepository.findByTutarGreaterThanEqual(
                tutar,
                pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Harcama> tarihAraligiIleGetir(
            LocalDateTime baslangic,
            LocalDateTime bitis,
            Pageable pageable
    ) {
        // Harcamalar, sisteme oluşturuldukları tarihe göre filtrelenir.
        return harcamaRepository.findByOlusturmaTarihiBetween(
                baslangic,
                bitis,
                pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Harcama> gerceklesmisDurumdakiler(
            Pageable pageable
    ) {
        return harcamaRepository.findByGerceklesmeTarihiIsNotNull(
                pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Harcama> gerceklesmemis(
            Pageable pageable
    ) {
        return harcamaRepository.findByGerceklesmeTarihiIsNull(
                pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal kampanyaToplamHarcama(
            Long kampanyaId,
            HarcamaDurumu durum,
            String paraBirimi,
            String cuzdanAdresi
    ) {
        kampanyaIcinOkumaYetkisiniDogrula(kampanyaId, cuzdanAdresi);
        return harcamaRepository.kampanyaToplamHarcamaTutari(
                kampanyaId,
                durum,
                paraBirimi
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Harcama> detayliGetir(
            Long harcamaId,
            String cuzdanAdresi) {
        Optional<Harcama> harcama =
                harcamaRepository.harcamaDetayiniGetir(harcamaId);
        harcama.ifPresent(value -> kampanyaIcinOkumaYetkisiniDogrula(
                value.getKampanya().getId(), cuzdanAdresi));
        return harcama;
    }

    @Override
    @Transactional(readOnly = true)
    public long kampanyaDurumluHarcamaSayisi(
            Long kampanyaId,
            HarcamaDurumu durum,
            String cuzdanAdresi
    ) {
        kampanyaIcinOkumaYetkisiniDogrula(kampanyaId, cuzdanAdresi);
        return harcamaRepository.countByKampanya_IdAndDurum(
                kampanyaId,
                durum
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Harcama> ara(
            String arama,
            Pageable pageable
    ) {
        return harcamaRepository.harcamaAra(
                arama,
                pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Harcama> kanitBelgeliHarcamalar(
            Pageable pageable
    ) {
        return harcamaRepository.kanitBelgeliHarcamalariGetir(
                pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Harcama> kanitBelgesizHarcamalar(
            Pageable pageable
    ) {
        return harcamaRepository.kanitBelgesizHarcamalariGetir(
                pageable
        );
    }

    private void kampanyaIcinOkumaYetkisiniDogrula(
            Long kampanyaId,
            String cuzdanAdresi) {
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
        Kampanya kampanya = kampanyaRepository.findById(kampanyaId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Kampanya", kampanyaId));
        boolean privileged = kullanici.getRol() == KullaniciRol.SISTEM_YONETICISI
                || kullanici.getRol() == KullaniciRol.DENETCI;
        boolean manager = kullanici.getRol() == KullaniciRol.KURUM_YONETICISI
                && kullanici.getKurum() != null
                && kullanici.getKurum().getId().equals(
                kampanya.getKurum().getId());
        if (!privileged && !manager) {
            throw new AccessDeniedException(
                    "Yalnızca yetkili kullanıcılar bu kampanyanın harcamalarını görebilir.");
        }
    }
}
