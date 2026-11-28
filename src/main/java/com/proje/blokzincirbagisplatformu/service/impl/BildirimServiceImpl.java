
package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.response.BildirimResponse;
import com.proje.blokzincirbagisplatformu.exception.EntityNotFoundException;
import com.proje.blokzincirbagisplatformu.mapper.BildirimMapper;
import com.proje.blokzincirbagisplatformu.model.Bildirim;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.BildirimDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BildirimTuru;
import com.proje.blokzincirbagisplatformu.repository.BildirimRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import com.proje.blokzincirbagisplatformu.service.BildirimService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@Transactional
public class BildirimServiceImpl extends TemelServiceImpl<Bildirim>
        implements BildirimService {

    private final BildirimRepository bildirimRepository;
    private final BildirimMapper bildirimMapper;
    private final KullaniciRepository kullaniciRepository;

    public BildirimServiceImpl(
            BildirimRepository bildirimRepository,
            BildirimMapper bildirimMapper,
            KullaniciRepository kullaniciRepository
    ) {
        super(bildirimRepository);
        this.bildirimRepository = bildirimRepository;
        this.bildirimMapper = bildirimMapper;
        this.kullaniciRepository = kullaniciRepository;
    }

    // 1. Kullanıcının tüm bildirimlerini getir
    @Override
    @Transactional(readOnly = true)
    public Page<BildirimResponse> kullaniciIdIleGetir(
            Long kullaniciId,
            Pageable pageable
    ) {
        return bildirimRepository
                .findByKullanici_Id(kullaniciId, pageable)
                .map(bildirimMapper::entityToResponse);
    }

    // 2. Kullanıcının belirli durumdaki bildirimlerini getir
    @Override
    @Transactional(readOnly = true)
    public Page<BildirimResponse> kullaniciVeDurumIleGetir(
            Long kullaniciId,
            BildirimDurumu durum,
            Pageable pageable
    ) {
        return bildirimRepository
                .findByKullanici_IdAndDurum(
                        kullaniciId, durum, pageable
                )
                .map(bildirimMapper::entityToResponse);
    }

    // 3. Kullanıcının belirli durumdaki bildirimlerini tarihe göre getir
    @Override
    @Transactional(readOnly = true)
    public Page<BildirimResponse> kullaniciDurumTarihSiraliGetir(
            Long kullaniciId,
            BildirimDurumu durum,
            Pageable pageable
    ) {
        return bildirimRepository
                .findByKullanici_IdAndDurumOrderByOlusturmaTarihiDesc(
                        kullaniciId, durum, pageable
                )
                .map(bildirimMapper::entityToResponse);
    }

    // 4. Bildirim türüne göre getir
    @Override
    @Transactional(readOnly = true)
    public Page<BildirimResponse> bildirimTuruIleGetir(
            BildirimTuru bildirimTuru,
            Pageable pageable
    ) {
        return bildirimRepository
                .findByBildirimTuru(bildirimTuru, pageable)
                .map(bildirimMapper::entityToResponse);
    }

    // 5. Kullanıcı ve bildirim türüne göre getir
    @Override
    @Transactional(readOnly = true)
    public Page<BildirimResponse> kullaniciVeTurIleGetir(
            Long kullaniciId,
            BildirimTuru bildirimTuru,
            Pageable pageable
    ) {
        return bildirimRepository
                .findByKullanici_IdAndBildirimTuru(
                        kullaniciId, bildirimTuru, pageable
                )
                .map(bildirimMapper::entityToResponse);
    }

    // 6. Kullanıcının okunmamış bildirim sayısını getir
    @Override
    @Transactional(readOnly = true)
    public long okunmamisBildirimSayisi(
            Long kullaniciId,
            BildirimDurumu durum
    ) {
        return bildirimRepository
                .countByKullanici_IdAndDurum(kullaniciId, durum);
    }

    // 7. Kullanıcının tarih aralığındaki bildirimlerini getir
    @Override
    @Transactional(readOnly = true)
    public Page<BildirimResponse> kullaniciTarihAraligiIleGetir(
            Long kullaniciId,
            LocalDateTime baslangic,
            LocalDateTime bitis,
            Pageable pageable
    ) {
        return bildirimRepository
                .findByKullanici_IdAndOlusturmaTarihiBetween(
                        kullaniciId, baslangic, bitis, pageable
                )
                .map(bildirimMapper::entityToResponse);
    }

    // 8. Belirli tarihten önceki bildirimleri getir
    @Override
    @Transactional(readOnly = true)
    public Page<BildirimResponse> okunmusDurumVeTarihtenOncekiler(
            BildirimDurumu durum,
            LocalDateTime tarih,
            Pageable pageable
    ) {
        return bildirimRepository
                .findByDurumAndOkunmaTarihiBefore(
                        durum, tarih, pageable
                )
                .map(bildirimMapper::entityToResponse);
    }

    // 9. Kullanıcının en yeni bildirimlerini getir
    @Override
    @Transactional(readOnly = true)
    public Page<BildirimResponse> enYeniBildirimleriGetir(
            Long kullaniciId,
            Pageable pageable
    ) {
        return bildirimRepository
                .enYeniBildirimleriGetir(kullaniciId, pageable)
                .map(bildirimMapper::entityToResponse);
    }

    // 10. Bildirimin kullanıcıya ait olup olmadığını kontrol et
    @Override
    @Transactional(readOnly = true)
    public boolean kullaniciyaAitMi(
            Long bildirimId,
            Long kullaniciId
    ) {
        return bildirimRepository
                .existsByIdAndKullanici_Id(bildirimId, kullaniciId);
    }

    // 11. Bildirimi okundu olarak işaretle
    @Override
    public BildirimResponse okunduIsaretle(
            Long bildirimId, Long kullaniciId) {

        Bildirim bildirim = bildirimRepository.findById(bildirimId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Bildirim", bildirimId
                        )
                );
        if (!bildirim.getKullanici().getId().equals(kullaniciId)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Bu bildirim size ait değil.");
        }

        bildirim.setDurum(BildirimDurumu.OKUNDU);
        bildirim.setOkunmaTarihi(LocalDateTime.now());

        Bildirim kaydedilenBildirim =
                bildirimRepository.save(bildirim);

        return bildirimMapper.entityToResponse(kaydedilenBildirim);
    }

    // 12. Otomatik bildirim oluştur
    @Override
    public Bildirim bildirimOlustur(
            Long kullaniciId,
            String baslik,
            String mesaj,
            BildirimTuru bildirimTuru
    ) {
        Kullanici kullanici = kullaniciRepository.findById(kullaniciId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Kullanici", kullaniciId
                        )
                );

        Bildirim bildirim = new Bildirim();
        bildirim.setBaslik(baslik);
        bildirim.setMesaj(mesaj);
        bildirim.setBildirimTuru(bildirimTuru);
        bildirim.setDurum(BildirimDurumu.OKUNMADI);
        bildirim.setKullanici(kullanici);

        return bildirimRepository.save(bildirim);
    }

    @Override
    public Bildirim bildirimOlusturBirKez(
            Long kullaniciId,
            String baslik,
            String mesaj,
            BildirimTuru bildirimTuru,
            String olayAnahtari) {
        return bildirimRepository.findByOlayAnahtari(olayAnahtari)
                .orElseGet(() -> {
                    Bildirim bildirim = bildirimOlustur(
                            kullaniciId, baslik, mesaj, bildirimTuru);
                    bildirim.setOlayAnahtari(olayAnahtari);
                    return bildirimRepository.save(bildirim);
                });
    }
}
