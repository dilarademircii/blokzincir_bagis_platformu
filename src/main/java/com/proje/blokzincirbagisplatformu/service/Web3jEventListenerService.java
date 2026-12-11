
package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.model.BlockchainEvent;
import com.proje.blokzincirbagisplatformu.model.BlockchainEventTaramaDurumu;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventTaramaDurumuRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.web3j.abi.EventEncoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Event;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameter;
import org.web3j.protocol.core.methods.request.EthFilter;
import org.web3j.protocol.core.methods.response.EthBlock;
import org.web3j.protocol.core.methods.response.EthLog;
import org.web3j.protocol.core.methods.response.Log;

import java.io.IOException;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class Web3jEventListenerService {

    private static final Logger logger =
            LoggerFactory.getLogger(Web3jEventListenerService.class);

    private static final long SEPOLIA_CHAIN_ID = 11155111L;
    private static final long INITIAL_BACKOFF_MS = 60_000L;
    private static final long MAX_BACKOFF_MS = 900_000L;

    private static final Event BAGIS_YAPILDI_EVENT = new Event(
            "BagisYapildi",
            Arrays.asList(
                    new TypeReference<Uint256>(true) {},
                    new TypeReference<Address>(true) {},
                    new TypeReference<Uint256>() {},
                    new TypeReference<Uint256>() {}
            ));

    private final Web3j web3j;
    private final BlockchainEventIngestionService ingestionService;
    private final BlockchainEventRepository eventRepository;
    private final BlockchainEventTaramaDurumuRepository cursorRepository;
    private final String contractAddress;
    private final long configuredStartBlock;
    private final int blockChunkSize;
    private final int reorgLookback;

    private volatile boolean chainIdVerified = false;
    private volatile long lastSuccessfulLatestBlock = -1L;
    private volatile long nextAllowedScanAtMs = 0L;
    private int consecutiveRateLimits = 0;

    public Web3jEventListenerService(
            Web3j web3j,
            BlockchainEventIngestionService ingestionService,
            BlockchainEventRepository eventRepository,
            BlockchainEventTaramaDurumuRepository cursorRepository,
            @Value("${blockchain.contract-address}") String contractAddress,
            @Value("${blockchain.event-scan-start-block:0}")
            long configuredStartBlock,
            @Value("${blockchain.event-scan-chunk-size:1000}")
            int blockChunkSize,
            @Value("${blockchain.confirmations:12}") int confirmations) {

        this.web3j = web3j;
        this.ingestionService = ingestionService;
        this.eventRepository = eventRepository;
        this.cursorRepository = cursorRepository;
        this.contractAddress = contractAddress;
        this.configuredStartBlock = configuredStartBlock;
        this.blockChunkSize = blockChunkSize;
        this.reorgLookback = confirmations + 2;

        if (configuredStartBlock < 0
                || blockChunkSize < 1
                || confirmations < 1) {
            throw new IllegalArgumentException(
                    "Blockchain event scan configuration is invalid.");
        }

        if (contractAddress == null || contractAddress.isBlank()) {
            logger.warn(
                    "Blockchain contract address is not configured. "
                            + "Scheduled event scanning is disabled.");
        } else if (!contractAddress.matches("0x[0-9a-fA-F]{40}")) {
            logger.error(
                    "Configured blockchain contract address is invalid. "
                            + "Scheduled event scanning is disabled.");
        }
    }

    @Scheduled(
            fixedDelayString =
                    "${blockchain.event-scan-interval-ms:60000}")
    public void blockchainEventleriniTara() {

        if (contractAddress == null || contractAddress.isBlank()) {
            logger.debug(
                    "Blockchain event scanning skipped: "
                            + "contract address is not configured.");
            return;
        }

        if (!contractAddress.matches("0x[0-9a-fA-F]{40}")) {
            logger.error(
                    "Blockchain event scanning skipped: "
                            + "contract address is invalid.");
            return;
        }

        long now = System.currentTimeMillis();
        if (now < nextAllowedScanAtMs) {
            logger.debug(
                    "Blockchain event taraması 429 backoff nedeniyle bekliyor ({} ms kaldı).",
                    nextAllowedScanAtMs - now);
            return;
        }

        try {
            if (!chainIdVerified) {
                BigInteger rpcChainId = web3j.ethChainId()
                        .send().getChainId();

                if (rpcChainId == null
                        || !BigInteger.valueOf(SEPOLIA_CHAIN_ID)
                        .equals(rpcChainId)) {
                    logger.error(
                            "Blockchain RPC chain ID does not match "
                                    + "configured Sepolia network.");
                    return;
                }
                chainIdVerified = true;
            }

            BigInteger latestBlock = web3j.ethBlockNumber()
                    .send().getBlockNumber();

            if (latestBlock == null || latestBlock.signum() < 0) {
                logger.warn(
                        "Blockchain RPC geçerli son blok döndürmedi.");
                return;
            }

            long latest = latestBlock.longValueExact();

            long cursor = cursorRepository.findById(SEPOLIA_CHAIN_ID)
                    .map(BlockchainEventTaramaDurumu::getSonTarananBlok)
                    .orElse(configuredStartBlock - 1);

            if (latest <= lastSuccessfulLatestBlock && cursor >= latest) {
                consecutiveRateLimits = 0;
                return;
            }

            reorgKontrolEt(latest);

            long fromBlock = Math.max(
                    configuredStartBlock,
                    Math.max(0, cursor - reorgLookback + 1));

            if (fromBlock > latest) {
                lastSuccessfulLatestBlock = latest;
                consecutiveRateLimits = 0;
                return;
            }

            long toBlock = Math.min(
                    latest,
                    fromBlock + blockChunkSize - 1L);

            loglariKaydet(fromBlock, toBlock);

            if (toBlock >= latest) {
                lastSuccessfulLatestBlock = latest;
            }
            consecutiveRateLimits = 0;
            nextAllowedScanAtMs = 0L;

        } catch (IOException e) {
            if (rateLimitHatasiMi(e)) {
                rateLimitBackoffUygula(e);
            } else {
                logger.warn(
                        "Blockchain event taraması RPC hatası nedeniyle ertelendi; "
                                + "sonraki taramada aynı bloktan sürdürülecek.",
                        e);
            }

        } catch (ArithmeticException | IllegalArgumentException e) {
            logger.error(
                    "Blockchain event taraması başarısız oldu.",
                    e);

        } catch (RuntimeException e) {
            if (rateLimitHatasiMi(e)) {
                rateLimitBackoffUygula(e);
            } else {
                logger.error(
                        "Blockchain event taraması beklenmeyen bir hatayla "
                                + "başarısız oldu; tarama konumu ilerletilmedi.",
                        e);
            }
        }
    }

    private void rateLimitBackoffUygula(Throwable e) {
        consecutiveRateLimits++;
        int shift = Math.min(consecutiveRateLimits - 1, 4);
        long backoffMs = Math.min(MAX_BACKOFF_MS, INITIAL_BACKOFF_MS << shift);
        nextAllowedScanAtMs = System.currentTimeMillis() + backoffMs;
        logger.warn(
                "Blockchain RPC 429 Too Many Requests hatası alındı. "
                        + "{} sn beklenip aynı bloktan devam edilecek (deneme={}): {}",
                backoffMs / 1000,
                consecutiveRateLimits,
                e.getMessage());
    }

    private boolean rateLimitHatasiMi(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            String msg = current.getMessage();
            if (msg != null) {
                String lower = msg.toLowerCase();
                if (lower.contains("429")
                        || lower.contains("too many requests")
                        || lower.contains("rate limit")) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }

    private void loglariKaydet(long fromBlock, long toBlock)
            throws IOException {

        EthFilter filter = new EthFilter(
                DefaultBlockParameter.valueOf(
                        BigInteger.valueOf(fromBlock)),
                DefaultBlockParameter.valueOf(
                        BigInteger.valueOf(toBlock)),
                contractAddress);

        filter.addOptionalTopics(
                EventEncoder.encode(BAGIS_YAPILDI_EVENT));

        EthLog response = web3j.ethGetLogs(filter).send();

        if (response.hasError()) {
            throw new IOException(
                    "Blockchain RPC log sorgusunu reddetti: "
                            + response.getError().getMessage());
        }

        List<Log> logs = response.getLogs().stream()
                .map(result -> result.get())
                .filter(Log.class::isInstance)
                .map(Log.class::cast)
                .toList();

        ingestionService.kaydetVeIlerle(
                SEPOLIA_CHAIN_ID, logs, toBlock);
    }

    private void reorgKontrolEt(long latestBlock)
            throws IOException {

        long minimumBlock = Math.max(
                configuredStartBlock,
                latestBlock - reorgLookback + 1);

        List<BlockchainEvent> events = eventRepository
                .findByChainIdAndBlokNumarasiGreaterThanEqual(
                        SEPOLIA_CHAIN_ID, minimumBlock);

        Map<Long, String> canonicalHashes = new HashMap<>();

        for (BlockchainEvent event : events) {

            String canonicalHash =
                    canonicalHashes.get(event.getBlokNumarasi());

            if (canonicalHash == null) {

                EthBlock blockResponse = web3j.ethGetBlockByNumber(
                        DefaultBlockParameter.valueOf(
                                BigInteger.valueOf(
                                        event.getBlokNumarasi())),
                        false).send();

                if (blockResponse.hasError()) {
                    throw new IOException(
                            "Blockchain RPC blok sorgusunu reddetti: "
                                    + blockResponse.getError().getMessage());
                }

                EthBlock.Block block = blockResponse.getBlock();

                if (block == null || block.getHash() == null) {
                    continue;
                }

                canonicalHash = block.getHash();

                canonicalHashes.put(
                        event.getBlokNumarasi(), canonicalHash);
            }

            ingestionService.canonicalDurumunuUzlastir(
                    SEPOLIA_CHAIN_ID,
                    event.getBlokNumarasi(),
                    canonicalHash);
        }
    }
}
