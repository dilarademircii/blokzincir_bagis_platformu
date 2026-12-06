package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.model.Bagis;
import com.proje.blokzincirbagisplatformu.model.BlockchainIslem;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.enums.BagisDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BildirimTuru;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemTuru;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KampanyaDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.BagisRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import com.proje.blokzincirbagisplatformu.repository.KampanyaRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameter;
import org.web3j.protocol.core.methods.response.EthBlock;
import org.web3j.protocol.core.methods.response.TransactionReceipt;

import java.io.IOException;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class BlockchainBagisOnaylayici {

    private static final Logger logger =
            LoggerFactory.getLogger(BlockchainBagisOnaylayici.class);
    private static final long SEPOLIA_CHAIN_ID = 11155111L;
    private static final List<BlockchainIslemDurumu> TAKIP_EDILEN_DURUMLAR =
            List.of(
                    BlockchainIslemDurumu.BEKLEMEDE,
                    BlockchainIslemDurumu.ONAYLANDI
            );

    private final BlockchainIslemRepository blockchainIslemRepository;
    private final BagisRepository bagisRepository;
    private final KampanyaRepository kampanyaRepository;
    private final KullaniciRepository kullaniciRepository;
    private final BildirimService bildirimService;
    private final DenetimKaydiService denetimKaydiService;
    private final Web3j web3j;
    private final int gerekliOnaySayisi;

    public BlockchainBagisOnaylayici(
            BlockchainIslemRepository blockchainIslemRepository,
            BagisRepository bagisRepository,
            BildirimService bildirimService,
            DenetimKaydiService denetimKaydiService,
            Web3j web3j,
            int gerekliOnaySayisi
    ) {
        this(
                blockchainIslemRepository,
                bagisRepository,
                null,
                null,
                bildirimService,
                denetimKaydiService,
                web3j,
                gerekliOnaySayisi
        );
    }

    @Autowired
    public BlockchainBagisOnaylayici(
            BlockchainIslemRepository blockchainIslemRepository,
            BagisRepository bagisRepository,
            KampanyaRepository kampanyaRepository,
            KullaniciRepository kullaniciRepository,
            BildirimService bildirimService,
            DenetimKaydiService denetimKaydiService,
            Web3j web3j,
            @Value("${blockchain.confirmations:12}") int gerekliOnaySayisi
    ) {
        this.blockchainIslemRepository = blockchainIslemRepository;
        this.bagisRepository = bagisRepository;
        this.kampanyaRepository = kampanyaRepository;
        this.kullaniciRepository = kullaniciRepository;
        this.bildirimService = bildirimService;
        this.denetimKaydiService = denetimKaydiService;
        this.web3j = web3j;
        if (gerekliOnaySayisi < 1) {
            throw new IllegalArgumentException(
                    "Blockchain confirmation count must be at least one."
            );
        }
        this.gerekliOnaySayisi = gerekliOnaySayisi;
    }

    @Scheduled(
            fixedDelayString =
                    "${blockchain.confirmation-check-interval-ms:30000}"
    )
    @Transactional
    public void bekleyenBagislariUzlastir() {
        final BigInteger sonBlok;
        try {
            sonBlok = web3j.ethBlockNumber().send().getBlockNumber();
        } catch (IOException e) {
            logger.error("Blockchain son blok numarası alınamadı.", e);
            return;
        }

        List<BlockchainIslem> islemler =
                blockchainIslemRepository
                        .findByChainIdAndIslemTuruAndDurumIn(
                                SEPOLIA_CHAIN_ID,
                                BlockchainIslemTuru.BAGIS,
                                TAKIP_EDILEN_DURUMLAR
                        );

        for (BlockchainIslem islem : islemler) {
            try {
                islemUzlastir(islem, sonBlok);
            } catch (IOException e) {
                logger.error(
                        "Blockchain işlemi doğrulanamadı. Transaction hash: {}",
                        islem.getTransactionHash(),
                        e
                );
            }
        }
    }

    private void islemUzlastir(
            BlockchainIslem islem,
            BigInteger sonBlok
    ) throws IOException {
        Optional<TransactionReceipt> receipt =
                web3j.ethGetTransactionReceipt(islem.getTransactionHash())
                        .send()
                        .getTransactionReceipt();

        if (receipt.isEmpty()) {
            if (islem.getDurum() == BlockchainIslemDurumu.ONAYLANDI) {
                kayitliBlokCanonicalMi(islem);
            }
            return;
        }

        TransactionReceipt makbuz = receipt.get();
        if (!"0x1".equalsIgnoreCase(makbuz.getStatus())) {
            islemiGecersizKil(islem, "Transaction başarısız.");
            return;
        }
        if (makbuz.getBlockNumber() == null
                || makbuz.getBlockHash() == null
                || makbuz.getBlockHash().isBlank()) {
            logger.warn(
                    "Makbuz blok bilgisi eksik, işlem beklemede tutuluyor. Hash: {}",
                    islem.getTransactionHash()
            );
            return;
        }

        Optional<String> canonicalHash =
                canonicalBlokHashGetir(makbuz.getBlockNumber());
        if (canonicalHash.isEmpty()) {
            logger.warn(
                    "Makbuz bloğu RPC üzerinden bulunamadı. Hash: {}",
                    islem.getTransactionHash()
            );
            return;
        }

        onayDurumunuUygula(islem, sonBlok, makbuz, canonicalHash.get());
    }

    void onayDurumunuUygula(
            BlockchainIslem islem,
            BigInteger sonBlok,
            TransactionReceipt makbuz,
            String canonicalHash
    ) {
        if (!"0x1".equalsIgnoreCase(makbuz.getStatus())) {
            islemiGecersizKil(islem, "Transaction başarısız.");
            return;
        }
        if (makbuz.getBlockNumber() == null
                || makbuz.getBlockHash() == null
                || makbuz.getBlockHash().isBlank()) {
            logger.warn(
                    "Makbuz blok bilgisi eksik, işlem beklemede tutuluyor. Hash: {}",
                    islem.getTransactionHash()
            );
            return;
        }

        if (!canonicalHash.equalsIgnoreCase(makbuz.getBlockHash())
                || (islem.getBlokHash() != null
                && !islem.getBlokHash().equalsIgnoreCase(
                        makbuz.getBlockHash()
                ))) {
            islemiGecersizKil(islem, "Transaction bloğu canonical değil.");
            return;
        }

        if (islem.getBlokHash() == null) {
            islem.setBlokHash(makbuz.getBlockHash());
        }
        islem.setBlokNumarasi(makbuz.getBlockNumber().longValue());

        BigInteger onaySayisi = sonBlok
                .subtract(makbuz.getBlockNumber())
                .add(BigInteger.ONE);
        if (onaySayisi.compareTo(BigInteger.valueOf(gerekliOnaySayisi)) < 0
                || islem.getDurum() == BlockchainIslemDurumu.ONAYLANDI) {
            blockchainIslemRepository.save(islem);
            return;
        }

        Bagis bagis = islem.getBagis();
        if (bagis == null) {
            islemiGecersizKil(islem, "Blockchain işleminin bağışı bulunamadı.");
            return;
        }

        islem.setDurum(BlockchainIslemDurumu.ONAYLANDI);
        islem.setOnaylanmaTarihi(LocalDateTime.now());
        bagis.setDurum(BagisDurumu.BASARILI);
        denetimKaydiService.kayitOlusturBirKez(
                null,
                "BLOCKCHAIN_BAGIS_ONAYLANDI",
                "Bagis",
                bagis.getId(),
                BagisDurumu.BEKLEMEDE.name(),
                BagisDurumu.BASARILI.name(),
                null,
                "BLOCKCHAIN_BAGIS_ONAYLANDI:" + bagis.getId());
        blockchainIslemRepository.save(islem);
        bagisRepository.save(bagis);
        bildirimService.bildirimOlusturBirKez(
                bagis.getBagisci().getId(),
                "Bağışınız Başarıyla Doğrulandı",
                "Bağışınız Sepolia blockchain ağı üzerinde başarıyla onaylandı.",
                BildirimTuru.BAGIS,
                "BAGIS_BASARILI:" + bagis.getId()
        );
        kampanyaHedefiniKontrolEt(bagis.getKampanya());
        logger.info(
                "Bağış için gerekli blockchain onayları alındı. Hash: {}, onay: {}",
                islem.getTransactionHash(),
                onaySayisi
        );
    }

    private void kampanyaHedefiniKontrolEt(Kampanya kampanyaRef) {
        if (kampanyaRepository == null
                || kampanyaRef == null
                || kampanyaRef.getId() == null) {
            return;
        }
        Long kampanyaId = kampanyaRef.getId();
        Kampanya kampanya = kampanyaRepository
                .findByIdWithLock(kampanyaId)
                .orElse(null);
        if (kampanya == null || kampanya.getDurum() != KampanyaDurumu.AKTIF) {
            return;
        }
        java.math.BigDecimal basariliBagisToplami =
                bagisRepository.kampanyaBagisTutariGetir(
                        kampanyaId, BagisDurumu.BASARILI);
        if (basariliBagisToplami != null
                && kampanya.getHedefTutar() != null
                && basariliBagisToplami.compareTo(kampanya.getHedefTutar()) >= 0) {
            kampanya.setDurum(KampanyaDurumu.TAMAMLANDI);
            kampanyaRepository.save(kampanya);
            if (kullaniciRepository != null && kampanya.getKurum() != null) {
                kullaniciRepository.findByKurum_IdAndRol(
                                kampanya.getKurum().getId(),
                                KullaniciRol.KURUM_YONETICISI)
                        .stream()
                        .filter(k -> k.getHesapDurumu() == HesapDurumu.AKTIF)
                        .forEach(k -> bildirimService.bildirimOlusturBirKez(
                                k.getId(),
                                "Kampanya hedefi tamamlandı",
                                "Kampanya başarılı bağışlarla hedef tutarına ulaştı.",
                                BildirimTuru.KAMPANYA,
                                "KAMPANYA_HEDEFI:" + kampanyaId + ":"
                                        + k.getId()));
            }
        }
    }
    private void kayitliBlokCanonicalMi(BlockchainIslem islem)
            throws IOException {
        if (islem.getBlokNumarasi() == null || islem.getBlokHash() == null) {
            logger.warn(
                    "Eski onaylı işlemin blok kanıtı olmadığı için reorg doğrulanamıyor. Hash: {}",
                    islem.getTransactionHash()
            );
            return;
        }

        Optional<String> canonicalHash = canonicalBlokHashGetir(
                BigInteger.valueOf(islem.getBlokNumarasi())
        );

        if (canonicalHash.isPresent()
                && !canonicalHash.get().equalsIgnoreCase(islem.getBlokHash())) {

            logger.error(
                    "Reorg tespit edildi. İşlem otomatik başarısız yapılmadı; manuel mutabakat gerekli. Hash: {}",
                    islem.getTransactionHash()
            );
        }
    }

    private Optional<String> canonicalBlokHashGetir(BigInteger blockNumber)
            throws IOException {
        EthBlock response = web3j.ethGetBlockByNumber(
                DefaultBlockParameter.valueOf(blockNumber),
                false
        ).send();
        EthBlock.Block block = response.getBlock();
        return Optional.ofNullable(block)
                .map(EthBlock.Block::getHash)
                .filter(hash -> hash != null && !hash.isBlank());
    }

    private void islemiGecersizKil(BlockchainIslem islem, String neden) {
        boolean yeniBasarisizlik =
                islem.getDurum() != BlockchainIslemDurumu.BASARISIZ;
        islem.setDurum(BlockchainIslemDurumu.BASARISIZ);
        islem.setOnaylanmaTarihi(null);
        blockchainIslemRepository.save(islem);

        Bagis bagis = islem.getBagis();
        boolean bagisBasarisizYapildi = bagis != null
                && bagis.getDurum() == BagisDurumu.BEKLEMEDE;
        if (bagisBasarisizYapildi) {
            bagis.setDurum(BagisDurumu.BASARISIZ);
            bagisRepository.save(bagis);
        }
        if (yeniBasarisizlik && bagis != null) {
            denetimKaydiService.kayitOlusturBirKez(
                    null,
                    "BLOCKCHAIN_BAGIS_BASARISIZ",
                    "Bagis",
                    bagis.getId(),
                    null,
                    neden,
                    null,
                    "BLOCKCHAIN_BAGIS_BASARISIZ:" + bagis.getId());
            if (bagisBasarisizYapildi && bagis.getBagisci() != null) {
                bildirimService.bildirimOlusturBirKez(
                        bagis.getBagisci().getId(),
                        "Bağış doğrulanamadı",
                        "Bağış işleminiz blockchain üzerinde doğrulanamadı.",
                        BildirimTuru.BAGIS,
                        "BAGIS_BASARISIZ:" + bagis.getId());
            }
        }
        logger.warn(
                "{} Transaction hash: {}",
                neden,
                islem.getTransactionHash()
        );
    }
}
