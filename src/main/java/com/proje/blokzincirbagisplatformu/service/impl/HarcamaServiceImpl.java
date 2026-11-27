
package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.request.HarcamaRequest;
import com.proje.blokzincirbagisplatformu.exception.EntityNotFoundException;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Harcama;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.Tedarikci;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HarcamaDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KampanyaDurumu;
import com.proje.blokzincirbagisplatformu.mapper.HarcamaMapper;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.HarcamaRepository;
import com.proje.blokzincirbagisplatformu.repository.KampanyaRepository;
import com.proje.blokzincirbagisplatformu.repository.TedarikciRepository;
import com.proje.blokzincirbagisplatformu.service.HarcamaService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
    private final HarcamaMapper harcamaMapper;

    public HarcamaServiceImpl(
            HarcamaRepository harcamaRepository,
            CuzdanRepository cuzdanRepository,
            KampanyaRepository kampanyaRepository,
            TedarikciRepository tedarikciRepository,
            HarcamaMapper harcamaMapper
    ) {
        super(harcamaRepository);

        this.harcamaRepository = harcamaRepository;
        this.cuzdanRepository = cuzdanRepository;
        this.kampanyaRepository = kampanyaRepository;
        this.tedarikciRepository = tedarikciRepository;
        this.harcamaMapper = harcamaMapper;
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

        // 3. Kampanyayı bul.
        Kampanya kampanya = kampanyaRepository
                .findById(request.kampanyaId())
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Kampanya",
                                request.kampanyaId()
                        )
                );

        // 4. Kampanyanın aktif olup olmadığını kontrol et.
        if (kampanya.getDurum() != KampanyaDurumu.AKTIF) {
            throw new IllegalArgumentException(
                    "Yalnızca aktif kampanyalar için harcama oluşturulabilir."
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
    @Transactional(readOnly = true)
    public Page<Harcama> kampanyaIdIleGetir(
            Long kampanyaId,
            Pageable pageable
    ) {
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
            Pageable pageable
    ) {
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
            String paraBirimi
    ) {
        return harcamaRepository.kampanyaToplamHarcamaTutari(
                kampanyaId,
                durum,
                paraBirimi
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Harcama> detayliGetir(Long harcamaId) {
        return harcamaRepository.harcamaDetayiniGetir(harcamaId);
    }

    @Override
    @Transactional(readOnly = true)
    public long kampanyaDurumluHarcamaSayisi(
            Long kampanyaId,
            HarcamaDurumu durum
    ) {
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
}
