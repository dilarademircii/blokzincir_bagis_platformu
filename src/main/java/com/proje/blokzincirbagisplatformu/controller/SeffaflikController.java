package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.dto.response.HarcamaResponse;
import com.proje.blokzincirbagisplatformu.mapper.HarcamaMapper;
import com.proje.blokzincirbagisplatformu.model.Bagis;
import com.proje.blokzincirbagisplatformu.model.BlockchainIslem;
import com.proje.blokzincirbagisplatformu.model.Harcama;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.enums.BagisDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemTuru;
import com.proje.blokzincirbagisplatformu.model.enums.HarcamaDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HarcamaKategorisi;
import com.proje.blokzincirbagisplatformu.repository.BagisRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import com.proje.blokzincirbagisplatformu.repository.HarcamaRepository;
import com.proje.blokzincirbagisplatformu.repository.KampanyaRepository;
import com.proje.blokzincirbagisplatformu.repository.TeslimKaydiRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/seffaflik")
public class SeffaflikController {

    private final KampanyaRepository kampanyaRepository;
    private final BagisRepository bagisRepository;
    private final HarcamaRepository harcamaRepository;
    private final TeslimKaydiRepository teslimKaydiRepository;
    private final BlockchainIslemRepository blockchainIslemRepository;
    private final HarcamaMapper harcamaMapper;

    public SeffaflikController(
            KampanyaRepository kampanyaRepository,
            BagisRepository bagisRepository,
            HarcamaRepository harcamaRepository,
            TeslimKaydiRepository teslimKaydiRepository,
            BlockchainIslemRepository blockchainIslemRepository,
            HarcamaMapper harcamaMapper
    ) {
        this.kampanyaRepository = kampanyaRepository;
        this.bagisRepository = bagisRepository;
        this.harcamaRepository = harcamaRepository;
        this.teslimKaydiRepository = teslimKaydiRepository;
        this.blockchainIslemRepository = blockchainIslemRepository;
        this.harcamaMapper = harcamaMapper;
    }

    public record KategoriDagilimiItem(
            HarcamaKategorisi kategori,
            BigDecimal toplamTutar,
            long adet
    ) {}

    public record BlockchainIslemOzet(
            Long id,
            String transactionHash,
            BlockchainIslemTuru islemTuru,
            BlockchainIslemDurumu durum,
            BigDecimal tutar,
            LocalDateTime olusturmaTarihi
    ) {}

    public record SeffaflikOzetiResponse(
            Long kampanyaId,
            String kampanyaBasligi,
            String paraBirimi,
            BigDecimal toplamBagis,
            BigDecimal toplamHarcama,
            BigDecimal kalanBagis,
            List<KategoriDagilimiItem> kategoriDagilimi,
            List<HarcamaResponse> harcamalar,
            List<TeslimKaydiController.TeslimResponse> teslimler,
            List<BlockchainIslemOzet> blockchainIslemleri
    ) {}

    @GetMapping("/kampanya/{kampanyaId}")
    public ResponseEntity<SeffaflikOzetiResponse> kampanyaSeffaflikOzeti(@PathVariable Long kampanyaId) {
        Kampanya kampanya = kampanyaRepository.findById(kampanyaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Kampanya bulunamadı."));

        List<Bagis> basariliBagislar = bagisRepository
                .findByKampanya_IdAndDurum(kampanyaId, BagisDurumu.BASARILI);

        BigDecimal toplamBagis = basariliBagislar.stream()
                .map(b -> b.getTutar() != null ? b.getTutar() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Harcama> harcamalar = harcamaRepository
                .findByKampanya_Id(kampanyaId, Pageable.unpaged())
                .getContent();

        BigDecimal toplamHarcama = BigDecimal.ZERO;
        Map<HarcamaKategorisi, BigDecimal> kategoriTutar = new EnumMap<>(HarcamaKategorisi.class);
        Map<HarcamaKategorisi, Long> kategoriAdet = new EnumMap<>(HarcamaKategorisi.class);

        for (Harcama h : harcamalar) {
            if (h.getDurum() == HarcamaDurumu.REDDEDILDI || h.getDurum() == HarcamaDurumu.BASARISIZ) continue;
            BigDecimal tutar = h.getTutar() != null ? h.getTutar() : BigDecimal.ZERO;
            toplamHarcama = toplamHarcama.add(tutar);
            HarcamaKategorisi kat = h.getKategori() != null ? h.getKategori() : HarcamaKategorisi.DIGER;
            kategoriTutar.merge(kat, tutar, BigDecimal::add);
            kategoriAdet.merge(kat, 1L, Long::sum);
        }

        BigDecimal kalanBagis = toplamBagis.subtract(toplamHarcama).max(BigDecimal.ZERO);

        List<KategoriDagilimiItem> kategoriDagilimi = java.util.Arrays.stream(HarcamaKategorisi.values())
                .map(k -> new KategoriDagilimiItem(
                        k,
                        kategoriTutar.getOrDefault(k, BigDecimal.ZERO),
                        kategoriAdet.getOrDefault(k, 0L)
                ))
                .toList();

        List<HarcamaResponse> harcamaResponses = harcamalar.stream()
                .map(harcamaMapper::entityToResponse)
                .toList();

        List<TeslimKaydiController.TeslimResponse> teslimler = teslimKaydiRepository
                .findByKampanya_IdOrderByOlusturmaTarihiDesc(kampanyaId)
                .stream()
                .map(t -> new TeslimKaydiController.TeslimResponse(
                        t.getId(),
                        t.getKampanya().getId(),
                        t.getDurum(),
                        t.getAciklama(),
                        t.getTeslimTarihi(),
                        t.getKanitDosyaAdi(),
                        t.getKanitHash(),
                        t.getTransactionHash(),
                        t.getOlusturmaTarihi()
                ))
                .toList();

        List<BlockchainIslem> hamIslemler = new ArrayList<>();
        for (Bagis b : basariliBagislar) {
            hamIslemler.addAll(blockchainIslemRepository.findByBagis_Id(b.getId()));
        }
        for (Harcama h : harcamalar) {
            hamIslemler.addAll(blockchainIslemRepository.findByHarcama_Id(h.getId()));
        }

        List<BlockchainIslemOzet> blockchainIslemleri = hamIslemler.stream()
                .sorted(Comparator.comparing(
                        BlockchainIslem::getOlusturmaTarihi,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .map(i -> new BlockchainIslemOzet(
                        i.getId(),
                        i.getTransactionHash(),
                        i.getIslemTuru(),
                        i.getDurum(),
                        i.getTutar(),
                        i.getOlusturmaTarihi()
                ))
                .toList();

        return ResponseEntity.ok(new SeffaflikOzetiResponse(
                kampanya.getId(),
                kampanya.getBaslik(),
                kampanya.getParaBirimi(),
                toplamBagis,
                toplamHarcama,
                kalanBagis,
                kategoriDagilimi,
                harcamaResponses,
                teslimler,
                blockchainIslemleri
        ));
    }
}
