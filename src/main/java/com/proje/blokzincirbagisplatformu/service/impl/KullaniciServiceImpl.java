package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.request.KullaniciKayitRequest;
import com.proje.blokzincirbagisplatformu.mapper.KullaniciMapper;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.exception.EntityNotFoundException;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.model.enums.BildirimTuru;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import com.proje.blokzincirbagisplatformu.service.KullaniciService;
import com.proje.blokzincirbagisplatformu.service.BildirimService;
import com.proje.blokzincirbagisplatformu.service.DenetimKaydiService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@Transactional
public class KullaniciServiceImpl extends TemelServiceImpl<Kullanici>
        implements KullaniciService {

    private final KullaniciRepository kullaniciRepository;
    private final CuzdanRepository cuzdanRepository;
    private final KullaniciMapper kullaniciMapper;
    private final BildirimService bildirimService;
    private final DenetimKaydiService denetimKaydiService;

    public KullaniciServiceImpl(
            KullaniciRepository kullaniciRepository,
            CuzdanRepository cuzdanRepository,
            KullaniciMapper kullaniciMapper,
            BildirimService bildirimService,
            DenetimKaydiService denetimKaydiService
    ) {
        super(kullaniciRepository);
        this.kullaniciRepository = kullaniciRepository;
        this.cuzdanRepository = cuzdanRepository;
        this.kullaniciMapper = kullaniciMapper;
        this.bildirimService = bildirimService;
        this.denetimKaydiService = denetimKaydiService;
    }

    @Override
    public Kullanici kayitOlustur(KullaniciKayitRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String walletAddress = request.cuzdanAdresi().trim();

        if (kullaniciRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Bu e-posta adresi zaten kayıtlı."
            );
        }
        if (cuzdanRepository.existsByCuzdanAdresiIgnoreCase(walletAddress)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Bu cüzdan adresi zaten kayıtlı."
            );
        }

        Kullanici kullanici = kullaniciMapper.kayitRequestToEntity(request);
        kullanici.setEmail(email);
        kullanici.setRol(KullaniciRol.BAGISCI);
        kullanici.setHesapDurumu(HesapDurumu.AKTIF);
        kullanici.setKurum(null);
        kullanici.setSifreHash(null);
        Kullanici kaydedilenKullanici =
                kullaniciRepository.save(kullanici);

        Cuzdan cuzdan = new Cuzdan();
        cuzdan.setCuzdanAdresi(walletAddress);
        cuzdan.setAgAdi(request.agAdi().trim());
        cuzdan.setKullanici(kaydedilenKullanici);
        cuzdan.setDurum(CuzdanDurumu.DOGRULANMADI);
        cuzdanRepository.save(cuzdan);
        denetimKaydiService.kayitOlustur(
                kaydedilenKullanici.getId(),
                "KULLANICI_KAYDI_OLUSTURULDU",
                "Kullanici",
                kaydedilenKullanici.getId(),
                null,
                KullaniciRol.BAGISCI.name(),
                null);
        bildirimService.bildirimOlusturBirKez(
                kaydedilenKullanici.getId(),
                "Kayıt başarılı",
                "Hesabınız oluşturuldu. Cüzdan doğrulamasından sonra giriş yapabilirsiniz.",
                BildirimTuru.SISTEM,
                "KULLANICI_KAYDI:" + kaydedilenKullanici.getId());

        return kaydedilenKullanici;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean emailKayitliMi(String email) {
        return kullaniciRepository.existsByEmailIgnoreCase(email);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Kullanici> emailIleGetir(String email) {
        return kullaniciRepository.findByEmailIgnoreCase(email);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Kullanici> hesapDurumunaGoreGetir(HesapDurumu hesapDurumu, Pageable pageable) {
        return kullaniciRepository.findByHesapDurumu(hesapDurumu, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Kullanici> roleGoreGetir(KullaniciRol rol, Pageable pageable) {
        return kullaniciRepository.findByRol(rol, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Kullanici> kurumIdIleGetir(
            Long kurumId, Pageable pageable, String cuzdanAdresi) {
        kurumErisiminiDogrula(kurumId, cuzdanAdresi);
        return kullaniciRepository.findByKurum_Id(kurumId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Kullanici> kurumVeHesapDurumunaGoreGetir(
            Long kurumId, HesapDurumu hesapDurumu, Pageable pageable,
            String cuzdanAdresi) {
        kurumErisiminiDogrula(kurumId, cuzdanAdresi);
        return kullaniciRepository.findByKurum_IdAndHesapDurumu(kurumId, hesapDurumu, pageable);
    }


    @Override
    @Transactional(readOnly = true)
    public Page<Kullanici> ara(String arama, Pageable pageable) {
        if (arama == null || arama.isBlank()) {
            return Page.empty(pageable);
        }

        return kullaniciRepository.kullaniciAra(arama.trim(), pageable);
    }


    @Override
    @Transactional(readOnly = true)
    public List<Kullanici> tarihAraligiIleGetir(LocalDateTime baslangic, LocalDateTime bitis) {
        return kullaniciRepository.findByOlusturmaTarihiBetween(baslangic, bitis);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Kullanici> kurumsuKullanicilar(Pageable pageable) {
        return kullaniciRepository.findByKurumIsNull(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public long kurumRolluKullaniciSayisi(
            Long kurumId, KullaniciRol rol, String cuzdanAdresi) {
        kurumErisiminiDogrula(kurumId, cuzdanAdresi);
        return kullaniciRepository.countByKurum_IdAndRol(kurumId, rol);
    }

    @Override
    @Transactional(readOnly = true)
    public long kurumAktifHesapSayisi(
            Long kurumId, HesapDurumu hesapDurumu, String cuzdanAdresi) {
        kurumErisiminiDogrula(kurumId, cuzdanAdresi);
        return kullaniciRepository.countByKurum_IdAndHesapDurumu(kurumId, hesapDurumu);
    }

    private void kurumErisiminiDogrula(Long kurumId, String cuzdanAdresi) {
        Cuzdan wallet = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() -> new AccessDeniedException(
                        "Cüzdan doğrulanamadı."));
        Kullanici operator = wallet.getKullanici();
        if (wallet.getDurum() != CuzdanDurumu.DOGRULANDI
                || operator == null
                || operator.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new AccessDeniedException(
                    "Aktif ve doğrulanmış kullanıcı hesabı gereklidir.");
        }
        if (operator.getRol() == KullaniciRol.SISTEM_YONETICISI) {
            return;
        }
        if (operator.getRol() != KullaniciRol.KURUM_YONETICISI
                || operator.getKurum() == null
                || !operator.getKurum().getId().equals(kurumId)) {
            throw new AccessDeniedException(
                    "Yalnızca kendi kurumunuzun kullanıcılarına erişebilirsiniz.");
        }
    }

    @Override
    public Kullanici hesapDurumunuGuncelle(Long kullaniciId, HesapDurumu yeniDurum) {
        Kullanici kullanici = kullaniciGetir(kullaniciId);
        kullanici.setHesapDurumu(yeniDurum);
        return kullaniciRepository.save(kullanici);
    }

    // -------------------------------------------------------------------------
    private Kullanici kullaniciGetir(Long kullaniciId) {
        return kullaniciRepository.findById(kullaniciId)
                .orElseThrow(() -> new EntityNotFoundException("Kullanıcı", kullaniciId));
    }
    @Override
    @Transactional(readOnly = true)
    public List<Kullanici> tumunuGetir() {
        return kullaniciRepository.tumKullanicilariKurumlariylaGetir();
    }
    @Override
    public void sil(Long id) {
        Kullanici kullanici = kullaniciGetir(id);

        // Kullanıcıyı fiziksel olarak silme.
        // Hesabını pasife al ve cüzdan ilişkisini koru.
        kullanici.setHesapDurumu(HesapDurumu.PASIF);

        kullaniciRepository.save(kullanici);
    }
    @Override
    @Transactional(readOnly = true)
    public Optional<Kullanici> idIleGetir(Long id) {
        return kullaniciRepository.idIleKurumuylaGetir(id);
    }
}
