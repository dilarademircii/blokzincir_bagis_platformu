
package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.dto.request.KampanyaKararRequest;
import com.proje.blokzincirbagisplatformu.dto.request.KampanyaGuncelleRequest;
import com.proje.blokzincirbagisplatformu.dto.request.KampanyaRequest;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.enums.KampanyaDurumu;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface KampanyaService extends TemelService<Kampanya> {

    Kampanya kampanyaOlustur(KampanyaRequest request, String actorWalletAddress);

    Kampanya kampanyaGuncelle(
            Long kampanyaId,
            KampanyaGuncelleRequest request,
            String actorWalletAddress
    );

    Kampanya onayaGonder(Long kampanyaId, String actorWalletAddress);

    Kampanya kampanyaKarariVer(
            Long kampanyaId,
            KampanyaKararRequest request,
            String adminWalletAddress
    );

    Kampanya iptalEt(Long kampanyaId, String actorWalletAddress);

    Page<Kampanya> kurumIdIleGetir(Long kurumId, Pageable pageable);

    Page<Kampanya> durumaGoreGetir(KampanyaDurumu durum, Pageable pageable);

    Page<Kampanya> kurumVeDurumaGoreGetir(
            Long kurumId, KampanyaDurumu durum, Pageable pageable);

    Page<Kampanya> basligaGoreAra(String baslik, Pageable pageable);

    Page<Kampanya> hedefTutarinUzerindekiler(
            BigDecimal hedefTutar, Pageable pageable);

    List<Kampanya> baslangicTarihiAraligiIleGetir(
            LocalDateTime baslangic, LocalDateTime bitis);

    List<Kampanya> bitisTarihiGecmisler(LocalDateTime tarih);

    Page<Kampanya> devamEdenKampanyalariGetir(
            KampanyaDurumu durum, LocalDateTime simdi, Pageable pageable);

    Optional<Kampanya> kurumuylaBirlikteBul(Long kampanyaId);

    Optional<Kampanya> erisilebilirKampanyaGetir(
            Long kampanyaId,
            String actorWalletAddress
    );

    Page<Kampanya> ara(String arama, Pageable pageable);

    long kurumKampanyaSayisi(Long kurumId);

    long kurumDurumluKampanyaSayisi(
            Long kurumId, KampanyaDurumu durum);
}
