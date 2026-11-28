
package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.dto.request.KurumBasvuruKararRequest;
import com.proje.blokzincirbagisplatformu.dto.request.KurumRequest;
import com.proje.blokzincirbagisplatformu.model.KurumBasvurusu;
import com.proje.blokzincirbagisplatformu.model.Kurum;
import com.proje.blokzincirbagisplatformu.model.enums.KurumBasvuruDurumu;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface KurumService extends TemelService<Kurum> {

    KurumBasvurusu kurumBasvurusuOlustur(
            KurumRequest request,
            String cuzdanAdresi
    );

    Page<KurumBasvurusu> basvurulariDurumaGoreGetir(
            KurumBasvuruDurumu durum,
            Pageable pageable
    );

    Page<KurumBasvurusu> kullaniciBasvurulariniGetir(
            String cuzdanAdresi,
            Pageable pageable
    );

    KurumBasvurusu basvuruDetayGetir(
            Long basvuruId, String cuzdanAdresi);

    KurumBasvurusu basvuruKarariVer(
            Long basvuruId,
            KurumBasvuruKararRequest request,
            String adminCuzdanAdresi
    );

    Optional<Kurum> vergiNumarasinaGoreGetir(String vergiNumarasi);

    Optional<Kurum> emailIleGetir(String email);

    Page<Kurum> adaGoreAra(String kurumAdi, Pageable pageable);

    Page<Kurum> aktiflikDurumunaGoreGetir(Boolean aktif, Pageable pageable);

    long kampanyaSayisiniGetir(Long kurumId);

    long kullaniciSayisiniGetir(Long kurumId);

    Kurum kurumDurumunuGuncelle(Long kurumId, Boolean aktif);
}
