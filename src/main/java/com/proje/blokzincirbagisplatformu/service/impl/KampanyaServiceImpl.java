
package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.request.KampanyaKararRequest;
import com.proje.blokzincirbagisplatformu.dto.request.KampanyaGuncelleRequest;
import com.proje.blokzincirbagisplatformu.dto.request.KampanyaRequest;
import com.proje.blokzincirbagisplatformu.mapper.KampanyaMapper;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.Kurum;
import com.proje.blokzincirbagisplatformu.model.enums.BildirimTuru;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KampanyaDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KampanyaRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import com.proje.blokzincirbagisplatformu.repository.KurumRepository;
import com.proje.blokzincirbagisplatformu.service.BildirimService;
import com.proje.blokzincirbagisplatformu.service.DenetimKaydiService;
import com.proje.blokzincirbagisplatformu.service.KampanyaService;
import com.proje.blokzincirbagisplatformu.exception.EntityNotFoundException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class KampanyaServiceImpl extends TemelServiceImpl<Kampanya>
        implements KampanyaService {

    private final KampanyaRepository kampanyaRepository;
    private final KurumRepository kurumRepository;
    private final KampanyaMapper kampanyaMapper;
    private final CuzdanRepository cuzdanRepository;
    private final KullaniciRepository kullaniciRepository;
    private final BildirimService bildirimService;
    private final DenetimKaydiService denetimKaydiService;

    public KampanyaServiceImpl(
            KampanyaRepository kampanyaRepository,
            KurumRepository kurumRepository,
            KampanyaMapper kampanyaMapper,
            CuzdanRepository cuzdanRepository,
            KullaniciRepository kullaniciRepository,
            BildirimService bildirimService,
            DenetimKaydiService denetimKaydiService) {

        super(kampanyaRepository);
        this.kampanyaRepository = kampanyaRepository;
        this.kurumRepository = kurumRepository;
        this.kampanyaMapper = kampanyaMapper;
        this.cuzdanRepository = cuzdanRepository;
        this.kullaniciRepository = kullaniciRepository;
        this.bildirimService = bildirimService;
        this.denetimKaydiService = denetimKaydiService;
    }

    @Override
    public Kampanya kampanyaOlustur(
            KampanyaRequest request,
            String actorWalletAddress) {

        Kullanici actor = aktifKullaniciGetir(actorWalletAddress);

        Kurum kurum = kurumRepository.findById(request.kurumId())
                .orElseThrow(() ->
                        new EntityNotFoundException("Kurum", request.kurumId()));

        if (!Boolean.TRUE.equals(kurum.getAktif())) {
            throw new IllegalArgumentException(
                    "Pasif kuruma kampanya oluşturulamaz.");
        }
        if (actor.getRol() == KullaniciRol.KURUM_YONETICISI
                && (actor.getKurum() == null
                || !actor.getKurum().getId().equals(kurum.getId()))) {
            throw new AccessDeniedException(
                    "Yalnızca kendi kurumunuz adına kampanya oluşturabilirsiniz.");
        }
        if (actor.getRol() != KullaniciRol.KURUM_YONETICISI
                && actor.getRol() != KullaniciRol.SISTEM_YONETICISI) {
            throw new AccessDeniedException("Kampanya oluşturma yetkiniz yok.");
        }

        if (request.bitisTarihi().isBefore(request.baslangicTarihi())) {
            throw new IllegalArgumentException(
                    "Bitiş tarihi başlangıç tarihinden önce olamaz.");
        }

        Kampanya kampanya = kampanyaMapper.requestToEntity(request);

        kampanya.setKurum(kurum);
        kampanya.setDurum(KampanyaDurumu.TASLAK);

        Kampanya kaydedilen = kampanyaRepository.save(kampanya);
        denetimKaydiService.kayitOlustur(
                actor.getId(), "KAMPANYA_OLUSTURULDU", "Kampanya",
                kaydedilen.getId(), null, KampanyaDurumu.TASLAK.name(), null);
        return kaydedilen;
    }

    @Override
    public Kampanya onayaGonder(Long kampanyaId, String actorWalletAddress) {
        Kullanici actor = aktifKullaniciGetir(actorWalletAddress);
        Kampanya kampanya = kampanyaRepository.findByIdWithLock(kampanyaId)
                .orElseThrow(() -> new EntityNotFoundException("Kampanya", kampanyaId));
        if (actor.getRol() != KullaniciRol.KURUM_YONETICISI
                || actor.getKurum() == null
                || !actor.getKurum().getId().equals(kampanya.getKurum().getId())) {
            throw new AccessDeniedException(
                    "Yalnızca kendi kurumunuzun kampanyasını onaya gönderebilirsiniz.");
        }
        if (!Boolean.TRUE.equals(kampanya.getKurum().getAktif())) {
            throw new IllegalArgumentException(
                    "Pasif kuruma ait kampanya onaya gönderilemez.");
        }
        if (kampanya.getDurum() != KampanyaDurumu.TASLAK) {
            throw new IllegalArgumentException(
                    "Yalnızca taslak kampanyalar onaya gönderilebilir.");
        }
        if (kampanya.getBitisTarihi() != null
                && !kampanya.getBitisTarihi().isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException(
                    "Bitiş tarihi geçmiş kampanya onaya gönderilemez.");
        }
        kampanya.setDurum(KampanyaDurumu.ONAY_BEKLIYOR);
        Kampanya saved = kampanyaRepository.save(kampanya);
        denetimKaydiService.kayitOlustur(
                actor.getId(), "KAMPANYA_ONAYA_GONDERILDI", "Kampanya",
                kampanyaId, KampanyaDurumu.TASLAK.name(),
                KampanyaDurumu.ONAY_BEKLIYOR.name(), null);
        return saved;
    }

    @Override
    public Kampanya kampanyaGuncelle(
            Long kampanyaId,
            KampanyaGuncelleRequest request,
            String actorWalletAddress) {
        Kullanici actor = aktifKullaniciGetir(actorWalletAddress);
        Kampanya kampanya = kampanyaRepository.findByIdWithLock(kampanyaId)
                .orElseThrow(() -> new EntityNotFoundException("Kampanya", kampanyaId));
        if (actor.getRol() == KullaniciRol.KURUM_YONETICISI) {
            if (actor.getKurum() == null
                    || !actor.getKurum().getId().equals(kampanya.getKurum().getId())) {
                throw new AccessDeniedException(
                        "Yalnızca kendi kurumunuzun kampanyasını güncelleyebilirsiniz.");
            }
        } else if (actor.getRol() != KullaniciRol.SISTEM_YONETICISI) {
            throw new AccessDeniedException("Kampanya güncelleme yetkiniz yok.");
        }
        if (kampanya.getDurum() != KampanyaDurumu.TASLAK
                && kampanya.getDurum() != KampanyaDurumu.REDDEDILDI) {
            throw new IllegalArgumentException(
                    "Yalnızca taslak veya reddedilmiş kampanya güncellenebilir.");
        }
        LocalDateTime baslangic = request.baslangicTarihi() != null
                ? request.baslangicTarihi() : kampanya.getBaslangicTarihi();
        LocalDateTime bitis = request.bitisTarihi() != null
                ? request.bitisTarihi() : kampanya.getBitisTarihi();
        if (baslangic != null && bitis != null && bitis.isBefore(baslangic)) {
            throw new IllegalArgumentException(
                    "Bitiş tarihi başlangıç tarihinden önce olamaz.");
        }
        kampanyaMapper.guncelleRequestToEntity(request, kampanya);
        kampanya.setDurum(KampanyaDurumu.TASLAK);
        Kampanya saved = kampanyaRepository.save(kampanya);
        denetimKaydiService.kayitOlustur(
                actor.getId(), "KAMPANYA_GUNCELLENDI", "Kampanya",
                kampanyaId, null, KampanyaDurumu.TASLAK.name(), null);
        return saved;
    }

    @Override
    public Kampanya kampanyaKarariVer(
            Long kampanyaId,
            KampanyaKararRequest request,
            String adminWalletAddress) {
        Kullanici admin = aktifKullaniciGetir(adminWalletAddress);
        if (admin.getRol() != KullaniciRol.SISTEM_YONETICISI) {
            throw new AccessDeniedException(
                    "Kampanya kararı yalnızca sistem yöneticisi tarafından verilebilir.");
        }
        Kampanya kampanya = kampanyaRepository.findByIdWithLock(kampanyaId)
                .orElseThrow(() -> new EntityNotFoundException("Kampanya", kampanyaId));
        if (kampanya.getDurum() != KampanyaDurumu.ONAY_BEKLIYOR) {
            throw new IllegalArgumentException(
                    "Yalnızca onay bekleyen kampanyalar karara bağlanabilir.");
        }
        KampanyaDurumu yeniDurum = request.karar();
        if (yeniDurum == KampanyaDurumu.AKTIF) {
            if (!Boolean.TRUE.equals(kampanya.getKurum().getAktif())) {
                throw new IllegalArgumentException(
                        "Pasif kuruma ait kampanya aktifleştirilemez.");
            }
            if (kampanya.getBitisTarihi() != null
                    && !kampanya.getBitisTarihi().isAfter(LocalDateTime.now())) {
                throw new IllegalArgumentException(
                        "Bitiş tarihi geçmiş kampanya aktifleştirilemez.");
            }
        } else if (yeniDurum == KampanyaDurumu.REDDEDILDI) {
            if (request.aciklama() == null || request.aciklama().isBlank()) {
                throw new IllegalArgumentException("Ret gerekçesi zorunludur.");
            }
        } else {
            throw new IllegalArgumentException(
                    "Kampanya yalnızca aktifleştirilebilir veya reddedilebilir.");
        }

        kampanya.setDurum(yeniDurum);
        Kampanya saved = kampanyaRepository.save(kampanya);
        denetimKaydiService.kayitOlustur(
                admin.getId(),
                yeniDurum == KampanyaDurumu.AKTIF
                        ? "KAMPANYA_ONAYLANDI" : "KAMPANYA_REDDEDILDI",
                "Kampanya",
                kampanyaId,
                KampanyaDurumu.ONAY_BEKLIYOR.name(),
                yeniDurum.name(),
                null);
        String message = yeniDurum == KampanyaDurumu.AKTIF
                ? "Kampanyanız onaylandı ve bağış kabul edebilir."
                : "Kampanyanız reddedildi. Gerekçe: " + request.aciklama().trim();
        kurumYoneticilerineBildirimGonder(kampanya, message);
        return saved;
    }

    @Override
    public Kampanya iptalEt(Long kampanyaId, String actorWalletAddress) {
        Kullanici actor = aktifKullaniciGetir(actorWalletAddress);
        Kampanya kampanya = kampanyaRepository.findByIdWithLock(kampanyaId)
                .orElseThrow(() -> new EntityNotFoundException("Kampanya", kampanyaId));
        if (actor.getRol() == KullaniciRol.KURUM_YONETICISI) {
            if (actor.getKurum() == null
                    || !actor.getKurum().getId().equals(kampanya.getKurum().getId())) {
                throw new AccessDeniedException(
                        "Yalnızca kendi kurumunuzun kampanyasını iptal edebilirsiniz.");
            }
        } else if (actor.getRol() != KullaniciRol.SISTEM_YONETICISI) {
            throw new AccessDeniedException("Kampanya iptal etme yetkiniz yok.");
        }
        if (kampanya.getDurum() != KampanyaDurumu.TASLAK
                && kampanya.getDurum() != KampanyaDurumu.ONAY_BEKLIYOR
                && kampanya.getDurum() != KampanyaDurumu.AKTIF) {
            throw new IllegalArgumentException(
                    "Bu durumdaki kampanya iptal edilemez.");
        }
        KampanyaDurumu eskiDurum = kampanya.getDurum();
        kampanya.setDurum(KampanyaDurumu.IPTAL);
        Kampanya saved = kampanyaRepository.save(kampanya);
        denetimKaydiService.kayitOlustur(
                actor.getId(), "KAMPANYA_IPTAL_EDILDI", "Kampanya",
                kampanyaId, eskiDurum.name(), KampanyaDurumu.IPTAL.name(), null);
        return saved;
    }
    @Override
    public List<Kampanya> tumunuGetir() {
        return kampanyaRepository.tumKampanyalariKurumlaGetir();
    }
    @Override
    @Transactional(readOnly = true)
    public Page<Kampanya> kurumIdIleGetir(Long kurumId, Pageable pageable) {
        return kampanyaRepository.findByKurum_Id(kurumId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Kampanya> durumaGoreGetir(
            KampanyaDurumu durum, Pageable pageable) {
        return kampanyaRepository.findByDurum(durum, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Kampanya> kurumVeDurumaGoreGetir(
            Long kurumId, KampanyaDurumu durum, Pageable pageable) {
        return kampanyaRepository.findByKurum_IdAndDurum(
                kurumId, durum, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Kampanya> basligaGoreAra(
            String baslik, Pageable pageable) {
        return kampanyaRepository.findByBaslikContainingIgnoreCase(
                baslik, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Kampanya> hedefTutarinUzerindekiler(
            BigDecimal hedefTutar, Pageable pageable) {
        return kampanyaRepository.findByHedefTutarGreaterThanEqual(
                hedefTutar, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Kampanya> baslangicTarihiAraligiIleGetir(
            LocalDateTime baslangic, LocalDateTime bitis) {
        return kampanyaRepository.findByBaslangicTarihiBetween(
                baslangic, bitis);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Kampanya> bitisTarihiGecmisler(LocalDateTime tarih) {
        return kampanyaRepository.findByBitisTarihiBefore(tarih);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Kampanya> devamEdenKampanyalariGetir(
            KampanyaDurumu durum, LocalDateTime simdi, Pageable pageable) {
        return kampanyaRepository.devamEdenKampanyalariGetir(
                durum, simdi, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Kampanya> kurumuylaBirlikteBul(Long kampanyaId) {
        return kampanyaRepository.kurumuylaBirlikteBul(kampanyaId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Kampanya> erisilebilirKampanyaGetir(
            Long kampanyaId,
            String actorWalletAddress) {
        Optional<Kampanya> found =
                kampanyaRepository.kurumuylaBirlikteBul(kampanyaId);
        if (found.isEmpty()
                || found.get().getDurum() == KampanyaDurumu.AKTIF) {
            return found;
        }

        Kullanici actor = aktifKullaniciGetir(actorWalletAddress);
        boolean adminOrAuditor = actor.getRol() == KullaniciRol.SISTEM_YONETICISI
                || actor.getRol() == KullaniciRol.DENETCI;
        boolean ownInstitution = actor.getRol() == KullaniciRol.KURUM_YONETICISI
                && actor.getKurum() != null
                && actor.getKurum().getId().equals(found.get().getKurum().getId());
        if (!adminOrAuditor && !ownInstitution) {
            throw new AccessDeniedException("Bu kampanyaya erişim yetkiniz yok.");
        }
        return found;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Kampanya> ara(String arama, Pageable pageable) {
        return kampanyaRepository.kampanyaAra(arama, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public long kurumKampanyaSayisi(Long kurumId) {
        return kampanyaRepository.countByKurum_Id(kurumId);
    }

    @Override
    @Transactional(readOnly = true)
    public long kurumDurumluKampanyaSayisi(
            Long kurumId, KampanyaDurumu durum) {
        return kampanyaRepository.countByKurum_IdAndDurum(
                kurumId, durum);
    }

    private Kullanici aktifKullaniciGetir(String walletAddress) {
        if (walletAddress == null || walletAddress.isBlank()) {
            throw new AccessDeniedException("Cüzdan doğrulanamadı.");
        }
        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(walletAddress)
                .orElseThrow(() -> new AccessDeniedException("Cüzdan doğrulanamadı."));
        Kullanici kullanici = cuzdan.getKullanici();
        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI
                || kullanici == null
                || kullanici.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new AccessDeniedException(
                    "Aktif ve doğrulanmış kullanıcı hesabı gereklidir.");
        }
        return kullanici;
    }

    private void kurumYoneticilerineBildirimGonder(
            Kampanya kampanya,
            String message) {
        kullaniciRepository.findByKurum_IdAndRol(
                        kampanya.getKurum().getId(),
                        KullaniciRol.KURUM_YONETICISI)
                .stream()
                .filter(k -> k.getHesapDurumu() == HesapDurumu.AKTIF)
                .forEach(k -> bildirimService.bildirimOlusturBirKez(
                        k.getId(), "Kampanya başvurusu sonucu", message,
                        BildirimTuru.KAMPANYA,
                        "KAMPANYA_KARARI:"
                                + kampanya.getId() + ":" + k.getId()));
    }
}
