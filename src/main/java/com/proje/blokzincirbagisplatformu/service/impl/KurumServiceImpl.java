
package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.request.KurumBasvuruKararRequest;
import com.proje.blokzincirbagisplatformu.dto.request.KurumRequest;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.Kurum;
import com.proje.blokzincirbagisplatformu.model.KurumBasvurusu;
import com.proje.blokzincirbagisplatformu.model.enums.BildirimTuru;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.model.enums.KurumBasvuruDurumu;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import com.proje.blokzincirbagisplatformu.repository.KurumBasvurusuRepository;
import com.proje.blokzincirbagisplatformu.repository.KurumRepository;
import com.proje.blokzincirbagisplatformu.service.BildirimService;
import com.proje.blokzincirbagisplatformu.service.DenetimKaydiService;
import com.proje.blokzincirbagisplatformu.service.KurumService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@Transactional
public class KurumServiceImpl extends TemelServiceImpl<Kurum>
        implements KurumService {

    private final KurumRepository kurumRepository;
    private final KurumBasvurusuRepository basvuruRepository;
    private final CuzdanRepository cuzdanRepository;
    private final KullaniciRepository kullaniciRepository;
    private final BildirimService bildirimService;
    private final DenetimKaydiService denetimKaydiService;

    public KurumServiceImpl(
            KurumRepository kurumRepository,
            KurumBasvurusuRepository basvuruRepository,
            CuzdanRepository cuzdanRepository,
            KullaniciRepository kullaniciRepository,
            BildirimService bildirimService,
            DenetimKaydiService denetimKaydiService) {
        super(kurumRepository);
        this.kurumRepository = kurumRepository;
        this.basvuruRepository = basvuruRepository;
        this.cuzdanRepository = cuzdanRepository;
        this.kullaniciRepository = kullaniciRepository;
        this.bildirimService = bildirimService;
        this.denetimKaydiService = denetimKaydiService;
    }

    @Override
    public KurumBasvurusu kurumBasvurusuOlustur(
            KurumRequest request,
            String cuzdanAdresi) {
        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() -> new AccessDeniedException("Cüzdan doğrulanamadı."));
        Kullanici basvuran = cuzdan.getKullanici();
        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI
                || basvuran == null
                || basvuran.getHesapDurumu() != HesapDurumu.AKTIF
                || basvuran.getRol() != KullaniciRol.BAGISCI
                || basvuran.getKurum() != null) {
            throw new AccessDeniedException(
                    "Aktif ve doğrulanmış bağışçı hesabıyla kurum başvurusu yapılabilir.");
        }

        String vergiNumarasi = request.vergiNumarasi().trim();
        if (kurumRepository.existsByVergiNumarasi(vergiNumarasi)
                || basvuruRepository.existsByVergiNumarasiAndDurum(
                vergiNumarasi, KurumBasvuruDurumu.BEKLEMEDE)) {
            throw new IllegalArgumentException(
                    "Bu vergi numarasıyla kayıtlı veya bekleyen bir kurum başvurusu bulunmaktadır.");
        }
        if (basvuruRepository.existsByBasvuran_IdAndDurum(
                basvuran.getId(), KurumBasvuruDurumu.BEKLEMEDE)) {
            throw new IllegalArgumentException(
                    "Bekleyen kurum başvurunuz sonuçlanmadan yeni başvuru yapamazsınız.");
        }

        KurumBasvurusu basvuru = new KurumBasvurusu();
        basvuru.setKurumAdi(request.kurumAdi().trim());
        basvuru.setVergiNumarasi(vergiNumarasi);
        basvuru.setAdres(trimToNull(request.adres()));
        basvuru.setTelefon(trimToNull(request.telefon()));
        basvuru.setEmail(trimToNull(request.email()));
        basvuru.setAciklama(trimToNull(request.aciklama()));
        basvuru.setBasvuran(basvuran);
        basvuru.setDurum(KurumBasvuruDurumu.BEKLEMEDE);
        KurumBasvurusu kaydedilenBasvuru = basvuruRepository.save(basvuru);
        denetimKaydiService.kayitOlustur(
                basvuran.getId(),
                "KURUM_BASVURUSU_OLUSTURULDU",
                "KurumBasvurusu",
                kaydedilenBasvuru.getId(),
                null,
                KurumBasvuruDurumu.BEKLEMEDE.name(),
                null);
        kullaniciRepository.findAllByRolAndHesapDurumu(
                        KullaniciRol.SISTEM_YONETICISI,
                        HesapDurumu.AKTIF)
                .forEach(admin -> bildirimService.bildirimOlusturBirKez(
                        admin.getId(),
                        "Yeni kurum başvurusu",
                        "İncelenmek üzere yeni bir kurum başvurusu alındı.",
                        BildirimTuru.SISTEM,
                        "KURUM_BASVURUSU_ALINDI:"
                                + kaydedilenBasvuru.getId() + ":"
                                + admin.getId()));
        return kaydedilenBasvuru;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<KurumBasvurusu> basvurulariDurumaGoreGetir(
            KurumBasvuruDurumu durum,
            Pageable pageable) {
        return basvuruRepository.findByDurum(durum, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<KurumBasvurusu> kullaniciBasvurulariniGetir(
            String cuzdanAdresi,
            Pageable pageable) {
        Kullanici user = girisKullanicisiniGetir(cuzdanAdresi);
        return basvuruRepository.findByBasvuran_Id(
                user.getId(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public KurumBasvurusu basvuruDetayGetir(
            Long basvuruId, String cuzdanAdresi) {
        Kullanici user = girisKullanicisiniGetir(cuzdanAdresi);
        KurumBasvurusu application = basvuruRepository.findById(basvuruId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Kurum başvurusu bulunamadı."));
        if (user.getRol() != KullaniciRol.SISTEM_YONETICISI
                && !application.getBasvuran().getId().equals(user.getId())) {
            throw new AccessDeniedException(
                    "Yalnızca kendi kurum başvurunuzu görüntüleyebilirsiniz.");
        }
        return application;
    }

    @Override
    public KurumBasvurusu basvuruKarariVer(
            Long basvuruId,
            KurumBasvuruKararRequest request,
            String adminCuzdanAdresi) {
        Kullanici admin = adminKullanicisiniGetir(adminCuzdanAdresi);
        KurumBasvurusu basvuru = basvuruRepository.findByIdForUpdate(basvuruId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Kurum başvurusu bulunamadı. Başvuru ID: " + basvuruId));
        if (basvuru.getDurum() != KurumBasvuruDurumu.BEKLEMEDE) {
            throw new IllegalArgumentException(
                    "Yalnızca bekleyen kurum başvuruları karara bağlanabilir.");
        }

        if (request.karar() == KurumBasvuruDurumu.ONAYLANDI) {
            if (kurumRepository.existsByVergiNumarasi(basvuru.getVergiNumarasi())) {
                throw new IllegalArgumentException(
                        "Bu vergi numarasıyla kayıtlı bir kurum zaten bulunmaktadır.");
            }
            Kurum kurum = new Kurum();
            kurum.setKurumAdi(basvuru.getKurumAdi());
            kurum.setVergiNumarasi(basvuru.getVergiNumarasi());
            kurum.setAdres(basvuru.getAdres());
            kurum.setTelefon(basvuru.getTelefon());
            kurum.setEmail(basvuru.getEmail());
            kurum.setAciklama(basvuru.getAciklama());
            kurum.setAktif(true);
            kurumRepository.save(kurum);

            Kullanici basvuran = basvuru.getBasvuran();
            if (basvuran.getHesapDurumu() != HesapDurumu.AKTIF
                    || basvuran.getRol() != KullaniciRol.BAGISCI
                    || basvuran.getKurum() != null) {
                throw new IllegalArgumentException(
                        "Başvuru sahibi artık kurum yöneticisi olarak atanamaz.");
            }
            basvuran.setRol(KullaniciRol.KURUM_YONETICISI);
            basvuran.setKurum(kurum);
            kullaniciRepository.save(basvuran);
            basvuru.setDurum(KurumBasvuruDurumu.ONAYLANDI);
        } else if (request.karar() == KurumBasvuruDurumu.REDDEDILDI) {
            if (request.aciklama() == null || request.aciklama().isBlank()) {
                throw new IllegalArgumentException("Ret gerekçesi zorunludur.");
            }
            basvuru.setDurum(KurumBasvuruDurumu.REDDEDILDI);
        } else {
            throw new IllegalArgumentException(
                    "Kurum başvurusu yalnızca onaylanabilir veya reddedilebilir.");
        }
        basvuru.setKararAciklamasi(trimToNull(request.aciklama()));
        basvuru.setKararTarihi(LocalDateTime.now());
        KurumBasvurusu kararVerilenBasvuru = basvuruRepository.save(basvuru);
        denetimKaydiService.kayitOlustur(
                admin.getId(),
                basvuru.getDurum() == KurumBasvuruDurumu.ONAYLANDI
                        ? "KURUM_BASVURUSU_ONAYLANDI"
                        : "KURUM_BASVURUSU_REDDEDILDI",
                "KurumBasvurusu",
                basvuru.getId(),
                KurumBasvuruDurumu.BEKLEMEDE.name(),
                basvuru.getDurum().name(),
                null);

        bildirimService.bildirimOlusturBirKez(
                basvuru.getBasvuran().getId(),
                "Kurum başvurusu sonucu",
                basvuru.getDurum() == KurumBasvuruDurumu.ONAYLANDI
                        ? "Kurum başvurunuz onaylandı."
                        : "Kurum başvurunuz reddedildi. Gerekçe: " + basvuru.getKararAciklamasi(),
                BildirimTuru.SISTEM,
                "KURUM_BASVURUSU_KARARI:" + basvuru.getId());
        return kararVerilenBasvuru;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Kurum> vergiNumarasinaGoreGetir(String vergiNumarasi) {
        return kurumRepository.findByVergiNumarasi(vergiNumarasi);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Kurum> emailIleGetir(String email) {
        return kurumRepository.findByEmail(email);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Kurum> adaGoreAra(String kurumAdi, Pageable pageable) {
        return kurumRepository.findByKurumAdiContainingIgnoreCase(
                kurumAdi, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Kurum> aktiflikDurumunaGoreGetir(
            Boolean aktif, Pageable pageable) {
        return kurumRepository.findByAktif(aktif, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public long kampanyaSayisiniGetir(Long kurumId) {
        kurumGetir(kurumId);
        return kurumRepository.kampanyaSayisiniGetir(kurumId);
    }

    @Override
    @Transactional(readOnly = true)
    public long kullaniciSayisiniGetir(Long kurumId) {
        kurumGetir(kurumId);
        return kurumRepository.kullaniciSayisiniGetir(kurumId);
    }

    @Override
    public Kurum kurumDurumunuGuncelle(Long kurumId, Boolean aktif) {
        Kurum kurum = kurumGetir(kurumId);
        kurum.setAktif(aktif);
        return kurumRepository.save(kurum);
    }

    private Kurum kurumGetir(Long kurumId) {
        return kurumRepository.findById(kurumId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Kurum bulunamadı. Kurum ID: " + kurumId));
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Kullanici girisKullanicisiniGetir(String cuzdanAdresi) {
        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() -> new AccessDeniedException(
                        "Cüzdan doğrulanamadı."));
        Kullanici user = cuzdan.getKullanici();
        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI
                || user == null
                || user.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new AccessDeniedException(
                    "Aktif ve doğrulanmış kullanıcı hesabı gereklidir.");
        }
        return user;
    }

    private Kullanici adminKullanicisiniGetir(String cuzdanAdresi) {
        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() -> new AccessDeniedException("Cüzdan doğrulanamadı."));
        Kullanici kullanici = cuzdan.getKullanici();
        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI
                || kullanici == null
                || kullanici.getHesapDurumu() != HesapDurumu.AKTIF
                || kullanici.getRol() != KullaniciRol.SISTEM_YONETICISI) {
            throw new AccessDeniedException(
                    "Kurum başvurusu kararı yalnızca aktif sistem yöneticisi tarafından verilebilir.");
        }
        return kullanici;
    }
}
