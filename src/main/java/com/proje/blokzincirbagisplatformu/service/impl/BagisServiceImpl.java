
package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.request.BagisRequest;
import com.proje.blokzincirbagisplatformu.exception.EntityNotFoundException;
import com.proje.blokzincirbagisplatformu.model.Bagis;
import com.proje.blokzincirbagisplatformu.model.BlockchainIslem;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.*;
import com.proje.blokzincirbagisplatformu.repository.BagisRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KampanyaRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import com.proje.blokzincirbagisplatformu.service.BagisService;
import com.proje.blokzincirbagisplatformu.service.BagisSozlesmesiService;
import com.proje.blokzincirbagisplatformu.service.BildirimService;
import com.proje.blokzincirbagisplatformu.service.DenetimKaydiService;

import jakarta.transaction.Transactional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import org.web3j.abi.EventEncoder;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.FunctionReturnDecoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Event;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameter;
import org.web3j.protocol.core.methods.response.EthBlock;
import org.web3j.protocol.core.methods.response.Log;
import org.web3j.protocol.core.methods.response.Transaction;
import org.web3j.protocol.core.methods.response.TransactionReceipt;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@Transactional
public class BagisServiceImpl extends TemelServiceImpl<Bagis>
        implements BagisService {

    private static final Logger logger =
            LoggerFactory.getLogger(BagisServiceImpl.class);

    private static final BigDecimal WEI_CARPANI =
            new BigDecimal("1000000000000000000");

    private static final BigInteger SEPOLIA_CHAIN_ID =
            BigInteger.valueOf(11155111);

    private final BagisRepository bagisRepository;
    private final KampanyaRepository kampanyaRepository;
    private final KullaniciRepository kullaniciRepository;
    private final CuzdanRepository cuzdanRepository;
    private final BildirimService bildirimService;
    private final DenetimKaydiService denetimKaydiService;
    private final BagisSozlesmesiService bagisSozlesmesiService;
    private final BlockchainIslemRepository blockchainIslemRepository;
    private final Web3j web3j;

    @Value("${blockchain.confirmations:12}")
    private int gerekliOnaySayisi;

    // Solidity sözleşmesindeki BagisYapildi event tanımı
    private static final Event BAGIS_YAPILDI_EVENT = new Event(
            "BagisYapildi",
            Arrays.asList(
                    new TypeReference<Uint256>(true) {},
                    new TypeReference<Address>(true) {},
                    new TypeReference<Uint256>() {},
                    new TypeReference<Uint256>() {}
            )
    );

    public BagisServiceImpl(
            BagisRepository bagisRepository,
            KampanyaRepository kampanyaRepository,
            KullaniciRepository kullaniciRepository,
            CuzdanRepository cuzdanRepository,
            BildirimService bildirimService,
            DenetimKaydiService denetimKaydiService,
            BagisSozlesmesiService bagisSozlesmesiService,
            BlockchainIslemRepository blockchainIslemRepository,
            Web3j web3j
    ) {
        super(bagisRepository);
        this.bagisRepository = bagisRepository;
        this.kampanyaRepository = kampanyaRepository;
        this.kullaniciRepository = kullaniciRepository;
        this.cuzdanRepository = cuzdanRepository;
        this.bildirimService = bildirimService;
        this.denetimKaydiService = denetimKaydiService;
        this.bagisSozlesmesiService = bagisSozlesmesiService;
        this.blockchainIslemRepository = blockchainIslemRepository;
        this.web3j = web3j;
    }

    @Override
    public Bagis bagisOlustur(String cuzdanAdresi, BagisRequest request) {

        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cüzdan bulunamadı."
                ));

        if (!cuzdan.getId().equals(request.cuzdanId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Bu cüzdan adına bağış yapamazsınız."
            );
        }

        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Bağış yapmak için doğrulanmış cüzdan gereklidir."
            );
        }

        Kullanici bagisci = kullaniciRepository
                .findById(cuzdan.getKullanici().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Bağışçı bulunamadı."
                ));

        if (bagisci.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Aktif olmayan hesaplar bağış yapamaz."
            );
        }
        if (bagisci.getRol() != KullaniciRol.BAGISCI) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Yalnızca bağışçı hesapları bağış yapabilir."
            );
        }

        Kampanya kampanya = kampanyaRepository
                .findById(request.kampanyaId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Kampanya bulunamadı."
                ));

        if (kampanya.getDurum() != KampanyaDurumu.AKTIF) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Bu kampanya bağış kabul etmiyor."
            );
        }

        LocalDateTime simdi = LocalDateTime.now();

        if (kampanya.getBaslangicTarihi() != null
                && kampanya.getBaslangicTarihi().isAfter(simdi)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Kampanya henüz başlamadı."
            );
        }

        if (kampanya.getBitisTarihi() != null
                && kampanya.getBitisTarihi().isBefore(simdi)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Kampanyanın bağış süresi sona erdi."
            );
        }

        if (request.paraBirimi() != null
                && !request.paraBirimi().equalsIgnoreCase(
                kampanya.getParaBirimi())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Bağış para birimi kampanya para birimiyle aynı olmalıdır."
            );
        }

        Bagis bagis = new Bagis();

        bagis.setTutar(request.tutar());
        bagis.setParaBirimi(kampanya.getParaBirimi());
        bagis.setKampanya(kampanya);
        bagis.setBagisci(bagisci);
        bagis.setCuzdan(cuzdan);

        // Blockchain doğrulaması yapılana kadar bağış beklemede kalır.
        bagis.setDurum(BagisDurumu.BEKLEMEDE);

        Bagis kaydedilenBagis = bagisRepository.save(bagis);
        denetimKaydiService.kayitOlusturBirKez(
                bagisci.getId(),
                "BAGIS_OLUSTURULDU",
                "Bagis",
                kaydedilenBagis.getId(),
                null,
                BagisDurumu.BEKLEMEDE.name(),
                null,
                "BAGIS_OLUSTURULDU:" + kaydedilenBagis.getId());

        bildirimService.bildirimOlusturBirKez(
                bagisci.getId(),
                "Bağış Talebiniz Alındı",
                "Bağış talebiniz oluşturuldu. Sepolia blockchain ağı üzerinde doğrulanması bekleniyor.",
                BildirimTuru.BAGIS,
                "BAGIS_OLUSTURULDU:" + kaydedilenBagis.getId()
        );

        return bagisRepository.findById(kaydedilenBagis.getId())
                .orElseThrow(() -> new EntityNotFoundException(
                        "Bağış kaydı oluşturulamadı."
                ));
    }

    @Override
    public Bagis blockchainBagisiniDogrula(
            Long bagisId,
            String transactionHash,
            String cuzdanAdresi
    ) {

        try {

            // 1. Gelen bilgilerin biçim kontrolü
            if (transactionHash == null
                    || !transactionHash.trim().matches("0x[0-9a-fA-F]{64}")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Geçersiz transaction hash."
                );
            }

            if (cuzdanAdresi == null
                    || !cuzdanAdresi.trim().matches("0x[0-9a-fA-F]{40}")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Geçersiz cüzdan adresi."
                );
            }

            // Hash değerini standart biçime getir.
            transactionHash = transactionHash.trim().toLowerCase(Locale.ROOT);
            cuzdanAdresi = cuzdanAdresi.trim();

            // 2. Bağış kaydını kilitleyerek getir.
            // Aynı bağış için eş zamanlı doğrulama isteklerini sıraya alır.
            Bagis bagis = bagisRepository.findByIdForUpdate(bagisId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Bağış bulunamadı."
                    ));

            // 3. Cüzdan kontrolü
            if (bagis.getCuzdan() == null
                    || !bagis.getCuzdan().getCuzdanAdresi()
                    .equalsIgnoreCase(cuzdanAdresi)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Cüzdan adresi bağış kaydıyla eşleşmiyor."
                );
            }

            // 4. Daha önce kullanılmış transaction hash kontrolü
            Optional<BlockchainIslem> mevcutIslem =
                    blockchainIslemRepository.findByTransactionHash(transactionHash);
            BlockchainIslem yenidenKullanilacakIslem = null;

            if (mevcutIslem.isPresent()) {

                BlockchainIslem islem = mevcutIslem.get();
                boolean ayniBagis = islem.getIslemTuru() == BlockchainIslemTuru.BAGIS
                        && islem.getBagis() != null
                        && islem.getBagis().getId().equals(bagisId);

                // Aynı hash aynı bağış için daha önce doğrulanmışsa
                // tekrar işlem yapmak yerine mevcut başarılı kaydı döndür.
                if (ayniBagis
                        && islem.getDurum() == BlockchainIslemDurumu.ONAYLANDI
                        && bagis.getDurum() == BagisDurumu.BASARILI) {

                    logger.info(
                            "Bağış ID {} için transaction hash {} zaten doğrulanmış.",
                            bagisId,
                            transactionHash
                    );

                    return bagis;
                }

                if (ayniBagis && bagis.getDurum() == BagisDurumu.BEKLEMEDE) {
                    yenidenKullanilacakIslem = islem;
                } else {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                        "Bu transaction hash daha önce başka bir işlem için kullanılmış veya bağış kaydıyla tutarsız."
                    );
                }
            }

            // 5. Bağış durum kontrolü
            if (bagis.getDurum() != BagisDurumu.BEKLEMEDE) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Bağış doğrulama için beklemede olmalıdır. Mevcut durum: "
                                + bagis.getDurum()
                );
            }

            if (!"ETH".equalsIgnoreCase(bagis.getParaBirimi())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Blockchain bağışı için para birimi ETH olmalıdır."
                );
            }

            if (bagis.getTutar() == null
                    || bagis.getTutar().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Bağış tutarı sıfırdan büyük olmalıdır."
                );
            }

            // 6. Ethereum ağı kontrolü
            BigInteger agId = bagisSozlesmesiService.agIdGetir();

            if (!SEPOLIA_CHAIN_ID.equals(agId)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Bağlantı Sepolia ağına ait değil."
                );
            }

            // 7. Transaction makbuzunu getir
            TransactionReceipt makbuz =
                    bagisSozlesmesiService.islemMakbuzuGetir(
                            transactionHash
                    );

            if (makbuz == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Blockchain işlemi henüz bulunamadı."
                );
            }

            if (!"0x1".equalsIgnoreCase(makbuz.getStatus())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Blockchain işlemi başarısız."
                );
            }

            if (makbuz.getBlockNumber() == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Blockchain blok numarası alınamadı."
                );
            }

            if (makbuz.getBlockHash() == null
                    || makbuz.getBlockHash().isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Blockchain block hash is unavailable."
                );
            }

            if (makbuz.getTransactionHash() == null
                    || !makbuz.getTransactionHash()
                    .equalsIgnoreCase(transactionHash)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "İşlem makbuzunun transaction hash değeri eşleşmiyor."
                );
            }

            // 8. Sözleşme adresini getir
            String sozlesmeAdresi =
                    bagisSozlesmesiService.getContractAddress();

            if (sozlesmeAdresi == null
                    || !sozlesmeAdresi.matches("0x[0-9a-fA-F]{40}")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Akıllı sözleşme adresi geçersiz."
                );
            }

            logger.debug("RPC CHAIN ID: {}", agId);
            logger.debug("TRANSACTION HASH: {}", transactionHash);

            // 9. Transaction bilgilerini getir
            Transaction islem = web3j
                    .ethGetTransactionByHash(transactionHash)
                    .send()
                    .getTransaction()
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Blockchain işlemi bulunamadı."
                    ));

            logger.debug("İŞLEM TO: {}", islem.getTo());
            logger.debug("BEKLENEN SÖZLEŞME: {}", sozlesmeAdresi);

            // 10. İşlem doğru akıllı sözleşmeye mi gönderilmiş?
            if (islem.getTo() == null
                    || !islem.getTo().equalsIgnoreCase(sozlesmeAdresi)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "İşlem doğru akıllı sözleşmeye gönderilmemiş."
                );
            }

            // 11. İşlemi gönderen cüzdan kontrolü
            if (islem.getFrom() == null
                    || !islem.getFrom().equalsIgnoreCase(cuzdanAdresi)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "İşlemi gönderen cüzdan eşleşmiyor."
                );
            }

            BigInteger kampanyaId =
                    BigInteger.valueOf(bagis.getKampanya().getId());

            // 12. İşlemdeki fonksiyon ve kampanya ID kontrolü
            Function fonksiyon = new Function(
                    "bagisYap",
                    Arrays.asList(new Uint256(kampanyaId)),
                    Collections.emptyList()
            );

            String beklenenVeri = FunctionEncoder.encode(fonksiyon);

            if (!beklenenVeri.equalsIgnoreCase(islem.getInput())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "İşlemdeki kampanya bilgisi eşleşmiyor."
                );
            }

            // 13. ETH tutarını Wei üzerinden kontrol et
            BigInteger gonderilenWei = islem.getValue();

            if (gonderilenWei == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Blockchain işlem tutarı okunamadı."
                );
            }

            BigInteger beklenenWei;

            try {
                // 1 ETH = 10^18 Wei.
                // toBigIntegerExact küsuratlı Wei değerini sessizce kesmez.
                beklenenWei = bagis.getTutar()
                        .multiply(WEI_CARPANI)
                        .toBigIntegerExact();

            } catch (ArithmeticException e) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Bağış tutarı Wei hassasiyetini aşıyor."
                );
            }

            if (!gonderilenWei.equals(beklenenWei)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Blockchain işlemindeki bağış tutarı eşleşmiyor."
                );
            }

            // 14. Solidity BagisYapildi event kontrolü
            bagisEventiniDogrula(
                    makbuz,
                    sozlesmeAdresi,
                    kampanyaId,
                    cuzdanAdresi,
                    beklenenWei
            );

            // 15. Blockchain işlem kaydını oluştur
            BigInteger sonBlok = web3j.ethBlockNumber()
                    .send()
                    .getBlockNumber();
            EthBlock.Block canonicalBlok = web3j.ethGetBlockByNumber(
                            DefaultBlockParameter.valueOf(
                                    makbuz.getBlockNumber()
                            ),
                            false
                    )
                    .send()
                    .getBlock();
            String canonicalBlokHash = canonicalBlok == null
                    ? null
                    : canonicalBlok.getHash();
            if (canonicalBlokHash == null
                    || !canonicalBlokHash.equalsIgnoreCase(
                            makbuz.getBlockHash()
                    )) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Blockchain transaction block is not canonical."
                );
            }

            BigInteger onaySayisi = sonBlok
                    .subtract(makbuz.getBlockNumber())
                    .add(BigInteger.ONE);
            boolean yeterliOnay = onaySayisi.compareTo(
                    BigInteger.valueOf(gerekliOnaySayisi)
            ) >= 0;
            BlockchainIslem blockchainIslem = yenidenKullanilacakIslem == null
                    ? new BlockchainIslem()
                    : yenidenKullanilacakIslem;

            blockchainIslem.setIslemTuru(BlockchainIslemTuru.BAGIS);
            blockchainIslem.setDurum(yeterliOnay
                    ? BlockchainIslemDurumu.ONAYLANDI
                    : BlockchainIslemDurumu.BEKLEMEDE);
            blockchainIslem.setTransactionHash(transactionHash);
            blockchainIslem.setChainId(agId.longValue());
            blockchainIslem.setTutar(bagis.getTutar());
            blockchainIslem.setGonderenAdres(islem.getFrom());
            blockchainIslem.setAliciAdres(islem.getTo());
            blockchainIslem.setBagis(bagis);
            blockchainIslem.setBlokNumarasi(
                    makbuz.getBlockNumber().longValue()
            );
            blockchainIslem.setBlokHash(makbuz.getBlockHash());
            blockchainIslem.setOnaylanmaTarihi(
                    yeterliOnay ? LocalDateTime.now() : null
            );

            blockchainIslemRepository.save(blockchainIslem);

            // 16. Blockchain doğrulaması başarılı olduğu için bağışı onayla.
            bagis.setDurum(
                    yeterliOnay ? BagisDurumu.BASARILI : BagisDurumu.BEKLEMEDE
            );

            Bagis kaydedilenBagis = bagisRepository.save(bagis);
            denetimKaydiService.kayitOlusturBirKez(
                    bagis.getBagisci().getId(),
                    yeterliOnay
                            ? "BLOCKCHAIN_BAGIS_ONAYLANDI"
                            : "BLOCKCHAIN_BAGIS_BEKLEMEDE",
                    "Bagis",
                    bagis.getId(),
                    null,
                    bagis.getDurum().name(),
                    null,
                    yeterliOnay
                            ? "BLOCKCHAIN_BAGIS_ONAYLANDI:" + bagis.getId()
                            : "BLOCKCHAIN_BAGIS_BEKLEMEDE:"
                                    + bagis.getId() + ":" + transactionHash);

            // 17. Başarılı bağış bildirimi
            if (yeterliOnay) {
                bildirimService.bildirimOlusturBirKez(
                    bagis.getBagisci().getId(),
                    "Bağışınız Başarıyla Doğrulandı",
                    "Bağışınız Sepolia blockchain ağı üzerinde başarıyla onaylandı.",
                    BildirimTuru.BAGIS,
                    "BAGIS_BASARILI:" + bagis.getId()
                );
                kampanyaHedefiniKontrolEt(bagis.getKampanya().getId());
            }

            logger.info(
                    "Bağış başarıyla doğrulandı. Bağış ID: {}, Hash: {}",
                    bagisId,
                    transactionHash
            );

            // 18. İlişkili verileri yeniden yükle
            return bagisRepository.findById(kaydedilenBagis.getId())
                    .orElseThrow(() -> new EntityNotFoundException(
                            "Doğrulanan bağış kaydı bulunamadı."
                    ));

        } catch (ResponseStatusException e) {
            throw e;

        } catch (Exception e) {
            logger.error(
                    "Blockchain bağış doğrulama hatası. Bağış ID: {}",
                    bagisId,
                    e
            );

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Blockchain bağış doğrulama hatası: " + e.getMessage(),
                    e
            );
        }
    }

    // BagisYapildi event verilerini doğrular
    private void bagisEventiniDogrula(
            TransactionReceipt makbuz,
            String sozlesmeAdresi,
            BigInteger beklenenKampanyaId,
            String beklenenBagisciAdresi,
            BigInteger beklenenWei
    ) {

        String eventTopic = EventEncoder.encode(BAGIS_YAPILDI_EVENT);

        String kampanyaTopic = "0x"
                + String.format("%064x", beklenenKampanyaId);

        BigInteger bagisciSayisalAdres = new BigInteger(
                beklenenBagisciAdresi.substring(2),
                16
        );

        String bagisciTopic = "0x"
                + String.format("%064x", bagisciSayisalAdres);

        List<Log> loglar = makbuz.getLogs();

        if (loglar == null || loglar.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Blockchain işleminde event kaydı bulunamadı."
            );
        }

        for (Log log : loglar) {

            // Event doğru sözleşmeden mi gelmiş?
            if (log.getAddress() == null
                    || !log.getAddress().equalsIgnoreCase(sozlesmeAdresi)) {
                continue;
            }

            List<String> topics = log.getTopics();

            if (topics == null || topics.size() != 3) {
                continue;
            }

            // Event imzası kontrolü
            if (!topics.get(0).equalsIgnoreCase(eventTopic)) {
                continue;
            }

            // Kampanya ID kontrolü
            if (!topics.get(1).equalsIgnoreCase(kampanyaTopic)) {
                continue;
            }

            // Bağışçı cüzdan adresi kontrolü
            if (!topics.get(2).equalsIgnoreCase(bagisciTopic)) {
                continue;
            }

            // Event'in indexed olmayan alanlarını çöz
            List<Type> eventVerileri = FunctionReturnDecoder.decode(
                    log.getData(),
                    BAGIS_YAPILDI_EVENT.getNonIndexedParameters()
            );

            if (eventVerileri.size() != 2) {
                continue;
            }

            BigInteger eventTutari =
                    ((Uint256) eventVerileri.get(0)).getValue();

            BigInteger eventZamani =
                    ((Uint256) eventVerileri.get(1)).getValue();

            // Event içindeki ETH tutarı kontrolü
            if (!eventTutari.equals(beklenenWei)) {
                continue;
            }

            // Event zaman damgası kontrolü
            if (eventZamani.signum() <= 0) {
                continue;
            }

            // Bütün kontroller başarılı
            return;
        }

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Blockchain işleminde geçerli BagisYapildi event kaydı bulunamadı."
        );
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Page<Bagis> bagisciIdIleGetir(
            Long bagisciId, Pageable pageable) {
        return bagisRepository.findByBagisci_Id(bagisciId, pageable);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Page<Bagis> kampanyaIdIleGetir(
            Long kampanyaId, Pageable pageable) {
        return bagisRepository.findByKampanya_Id(kampanyaId, pageable);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Page<Bagis> durumaGoreGetir(
            BagisDurumu durum, Pageable pageable) {
        return bagisRepository.findByDurum(durum, pageable);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Page<Bagis> bagisciVeDurumaGoreGetir(
            Long bagisciId, BagisDurumu durum, Pageable pageable) {
        return bagisRepository.findByBagisci_IdAndDurum(
                bagisciId, durum, pageable);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public List<Bagis> kampanyaVeDurumaGoreGetir(
            Long kampanyaId, BagisDurumu durum) {
        return bagisRepository.findByKampanya_IdAndDurum(
                kampanyaId, durum);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Page<Bagis> cuzdanIdIleGetir(
            Long cuzdanId, Pageable pageable) {
        return bagisRepository.findByCuzdan_Id(cuzdanId, pageable);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Page<Bagis> tarihAraligiIleGetir(
            LocalDateTime baslangic,
            LocalDateTime bitis,
            Pageable pageable) {
        return bagisRepository.findByOlusturmaTarihiBetween(
                baslangic, bitis, pageable);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public BigDecimal bagisciToplamTutarGetir(
            Long bagisciId, BagisDurumu durum) {
        return bagisRepository.toplamBagisTutariGetir(
                bagisciId, durum);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public BigDecimal kampanyaToplamTutarGetir(
            Long kampanyaId,
            BagisDurumu durum,
            String cuzdanAdresi) {
        kampanyaIstatistigineErisimiDogrula(kampanyaId, cuzdanAdresi);
        return bagisRepository.kampanyaBagisTutariGetir(
                kampanyaId, durum);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public boolean blockchainIslemiVarMi(Long bagisId) {
        bagisGetir(bagisId);
        return bagisRepository.blockchainIslemiVarMi(bagisId);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Optional<String> transactionHashGetir(Long bagisId) {
        return blockchainIslemRepository
                .findFirstByBagis_IdOrderByOlusturmaTarihiDesc(bagisId)
                .map(BlockchainIslem::getTransactionHash);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public boolean bagisVarMi(Long bagisciId, Long kampanyaId) {
        return bagisRepository.existsByBagisci_IdAndKampanya_Id(
                bagisciId, kampanyaId);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public long kampanyaBagisSayisi(
            Long kampanyaId,
            String cuzdanAdresi) {
        kampanyaIstatistigineErisimiDogrula(kampanyaId, cuzdanAdresi);
        return bagisRepository.countByKampanya_Id(kampanyaId);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public long bagisciBagisSayisi(Long bagisciId) {
        return bagisRepository.countByBagisci_Id(bagisciId);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Page<Bagis> cuzdanAdresiIleBagiscininBagislariniGetir(
            String cuzdanAdresi,
            Pageable pageable) {

        Long kullaniciId = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .map(c -> c.getKullanici().getId())
                .orElseGet(() -> kullaniciRepository
                        .findByEmailIgnoreCase(cuzdanAdresi)
                        .map(Kullanici::getId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Cüzdan bulunamadı."
                        )));

        return bagisRepository.findByBagisci_Id(
                kullaniciId,
                pageable
        );
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Optional<Bagis> erisilebilirBagisGetir(
            Long bagisId,
            String cuzdanAdresi) {
        Optional<Bagis> found = bagisRepository.findById(bagisId);
        if (found.isEmpty()) {
            return found;
        }
        Kullanici reader = aktifKullaniciGetir(cuzdanAdresi);
        Bagis bagis = found.get();
        boolean owner = bagis.getBagisci().getId().equals(reader.getId());
        boolean privileged = reader.getRol() == KullaniciRol.SISTEM_YONETICISI
                || reader.getRol() == KullaniciRol.DENETCI;
        boolean institutionManager =
                reader.getRol() == KullaniciRol.KURUM_YONETICISI
                        && reader.getKurum() != null
                        && reader.getKurum().getId().equals(
                        bagis.getKampanya().getKurum().getId());
        if (!owner && !privileged && !institutionManager) {
            throw new AccessDeniedException("Bu bağış kaydına erişim yetkiniz yok.");
        }
        return found;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Page<Bagis> yetkiliKampanyaBagislariniGetir(
            Long kampanyaId,
            String cuzdanAdresi,
            Pageable pageable) {
        Kullanici reader = aktifKullaniciGetir(cuzdanAdresi);
        Kampanya kampanya = kampanyaRepository.findById(kampanyaId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Kampanya", kampanyaId));
        boolean privileged = reader.getRol() == KullaniciRol.SISTEM_YONETICISI
                || reader.getRol() == KullaniciRol.DENETCI;
        boolean institutionManager =
                reader.getRol() == KullaniciRol.KURUM_YONETICISI
                        && reader.getKurum() != null
                        && reader.getKurum().getId().equals(
                        kampanya.getKurum().getId());
        if (!privileged && !institutionManager) {
            throw new AccessDeniedException(
                    "Kampanya bağışlarını inceleme yetkiniz yok.");
        }
        return bagisRepository.findByKampanya_Id(kampanyaId, pageable);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Page<Bagis> yetkiliDurumBagislariniGetir(
            BagisDurumu durum,
            String cuzdanAdresi,
            Pageable pageable) {
        Kullanici reader = aktifKullaniciGetir(cuzdanAdresi);
        if (reader.getRol() != KullaniciRol.SISTEM_YONETICISI
                && reader.getRol() != KullaniciRol.DENETCI) {
            throw new AccessDeniedException(
                    "Tüm bağışları listeleme yetkiniz yok.");
        }
        return bagisRepository.findByDurum(durum, pageable);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public BigDecimal yetkiliBagisciToplaminiGetir(
            Long bagisciId,
            BagisDurumu durum,
            String cuzdanAdresi) {
        Kullanici reader = aktifKullaniciGetir(cuzdanAdresi);
        bagisciIstatistigineErisimiDogrula(bagisciId, reader);
        return bagisRepository.toplamBagisTutariGetir(bagisciId, durum);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public long yetkiliBagisciSayisiniGetir(
            Long bagisciId,
            String cuzdanAdresi) {
        Kullanici reader = aktifKullaniciGetir(cuzdanAdresi);
        bagisciIstatistigineErisimiDogrula(bagisciId, reader);
        return bagisRepository.countByBagisci_Id(bagisciId);
    }

    private Kullanici aktifKullaniciGetir(String cuzdanAdresi) {
        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() -> new AccessDeniedException(
                        "Cüzdan doğrulanamadı."));
        Kullanici kullanici = cuzdan.getKullanici();
        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI
                || kullanici == null
                || kullanici.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new AccessDeniedException(
                    "Aktif ve doğrulanmış kullanıcı hesabı gereklidir.");
        }
        return kullanici;
    }

    private void kampanyaHedefiniKontrolEt(Long kampanyaId) {
        Kampanya kampanya = kampanyaRepository
                .findByIdWithLock(kampanyaId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Kampanya", kampanyaId));
        if (kampanya.getDurum() != KampanyaDurumu.AKTIF) {
            return;
        }
        BigDecimal basariliBagisToplami =
                bagisRepository.kampanyaBagisTutariGetir(
                        kampanyaId, BagisDurumu.BASARILI);
        if (basariliBagisToplami.compareTo(kampanya.getHedefTutar()) >= 0) {
            kampanya.setDurum(KampanyaDurumu.TAMAMLANDI);
            kampanyaRepository.save(kampanya);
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

    private void kampanyaIstatistigineErisimiDogrula(
            Long kampanyaId,
            String cuzdanAdresi) {
        Kampanya kampanya = kampanyaRepository.findById(kampanyaId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Kampanya", kampanyaId));
        if (kampanya.getDurum() == KampanyaDurumu.AKTIF) {
            return;
        }

        Kullanici reader = aktifKullaniciGetir(cuzdanAdresi);
        boolean privileged = reader.getRol() == KullaniciRol.SISTEM_YONETICISI
                || reader.getRol() == KullaniciRol.DENETCI;
        boolean institutionManager =
                reader.getRol() == KullaniciRol.KURUM_YONETICISI
                        && reader.getKurum() != null
                        && reader.getKurum().getId().equals(
                        kampanya.getKurum().getId());
        if (!privileged && !institutionManager) {
            throw new AccessDeniedException(
                    "Kampanya istatistiklerine erişim yetkiniz yok.");
        }
    }

    private void bagisciIstatistigineErisimiDogrula(
            Long bagisciId,
            Kullanici reader) {
        boolean self = reader.getId().equals(bagisciId);
        boolean privileged = reader.getRol() == KullaniciRol.SISTEM_YONETICISI
                || reader.getRol() == KullaniciRol.DENETCI;
        if (!self && !privileged) {
            throw new AccessDeniedException(
                    "Başka bir kullanıcının bağış istatistiklerine erişemezsiniz.");
        }
    }

    private Bagis bagisGetir(Long bagisId) {
        return bagisRepository.findById(bagisId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Bağış bulunamadı. ID: " + bagisId
                ));
    }
}
