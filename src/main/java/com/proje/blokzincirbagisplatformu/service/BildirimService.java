
package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.dto.response.BildirimResponse;
import com.proje.blokzincirbagisplatformu.model.Bildirim;
import com.proje.blokzincirbagisplatformu.model.enums.BildirimDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BildirimTuru;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface BildirimService extends TemelService<Bildirim> {

    Page<BildirimResponse> kullaniciIdIleGetir(
            Long kullaniciId, Pageable pageable);

    Page<BildirimResponse> kullaniciVeDurumIleGetir(
            Long kullaniciId, BildirimDurumu durum, Pageable pageable);

    Page<BildirimResponse> kullaniciDurumTarihSiraliGetir(
            Long kullaniciId, BildirimDurumu durum, Pageable pageable);

    Page<BildirimResponse> bildirimTuruIleGetir(
            BildirimTuru bildirimTuru, Pageable pageable);

    Page<BildirimResponse> kullaniciVeTurIleGetir(
            Long kullaniciId, BildirimTuru bildirimTuru, Pageable pageable);

    long okunmamisBildirimSayisi(
            Long kullaniciId, BildirimDurumu durum);

    Page<BildirimResponse> kullaniciTarihAraligiIleGetir(
            Long kullaniciId,
            LocalDateTime baslangic,
            LocalDateTime bitis,
            Pageable pageable);

    Page<BildirimResponse> okunmusDurumVeTarihtenOncekiler(
            BildirimDurumu durum,
            LocalDateTime tarih,
            Pageable pageable);

    Page<BildirimResponse> enYeniBildirimleriGetir(
            Long kullaniciId, Pageable pageable);

    boolean kullaniciyaAitMi(Long bildirimId, Long kullaniciId);

    BildirimResponse okunduIsaretle(Long bildirimId, Long kullaniciId);

    Bildirim bildirimOlustur(
            Long kullaniciId,
            String baslik,
            String mesaj,
            BildirimTuru bildirimTuru
    );

    Bildirim bildirimOlusturBirKez(
            Long kullaniciId,
            String baslik,
            String mesaj,
            BildirimTuru bildirimTuru,
            String olayAnahtari
    );
}
