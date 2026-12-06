
package com.proje.blokzincirbagisplatformu.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proje.blokzincirbagisplatformu.model.BlockchainEvent;
import com.proje.blokzincirbagisplatformu.model.BlockchainEventTaramaDurumu;
import com.proje.blokzincirbagisplatformu.model.BlockchainIslem;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventTaramaDurumuRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import com.proje.blokzincirbagisplatformu.service.BlockchainEventIngestionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.web3j.abi.EventEncoder;
import org.web3j.abi.FunctionReturnDecoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Event;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.protocol.core.methods.response.Log;
import org.web3j.utils.Numeric;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class BlockchainEventIngestionServiceImpl
        implements BlockchainEventIngestionService {

    private static final Logger logger =
            LoggerFactory.getLogger(BlockchainEventIngestionServiceImpl.class);

    private static final Event BAGIS_YAPILDI_EVENT = new Event(
            "BagisYapildi",
            Arrays.asList(
                    new TypeReference<Uint256>(true) {},
                    new TypeReference<Address>(true) {},
                    new TypeReference<Uint256>() {},
                    new TypeReference<Uint256>() {}
            ));

    private final BlockchainEventRepository eventRepository;
    private final BlockchainEventTaramaDurumuRepository cursorRepository;
    private final BlockchainIslemRepository islemRepository;
    private final ObjectMapper objectMapper;
    private final String contractAddress;

    public BlockchainEventIngestionServiceImpl(
            BlockchainEventRepository eventRepository,
            BlockchainEventTaramaDurumuRepository cursorRepository,
            BlockchainIslemRepository islemRepository,
            ObjectMapper objectMapper,
            @Value("${blockchain.contract-address}") String contractAddress) {

        this.eventRepository = eventRepository;
        this.cursorRepository = cursorRepository;
        this.islemRepository = islemRepository;
        this.objectMapper = objectMapper;
        this.contractAddress = contractAddress;

        if (contractAddress == null || contractAddress.isBlank()) {
            logger.warn(
                    "Blockchain contract address is not configured. Event ingestion is disabled.");
        } else if (!contractAddress.matches("0x[0-9a-fA-F]{40}")) {
            throw new IllegalArgumentException(
                    "Configured blockchain contract address is invalid.");
        }
    }

    @Override
    @Transactional
    public void kaydetVeIlerle(
            Long chainId, List<Log> logs, long tarananSonBlok) {

        if (contractAddress == null || contractAddress.isBlank()) {
            logger.debug(
                    "Blockchain event ingestion skipped: contract address is not configured.");
            return;
        }

        String signature = EventEncoder.encode(BAGIS_YAPILDI_EVENT);

        for (Log log : logs) {
            if (log.getTopics() == null || log.getTopics().isEmpty()
                    || !signature.equalsIgnoreCase(log.getTopics().get(0))) {
                continue;
            }

            if (log.getAddress() == null
                    || !log.getAddress().matches("0x[0-9a-fA-F]{40}")
                    || !contractAddress.equalsIgnoreCase(log.getAddress())) {
                logger.warn(
                        "Ignoring BagisYapildi log from unexpected contract address {}.",
                        log.getAddress());
                continue;
            }

            BlockchainEvent event = eventOlustur(chainId, log);

            Optional<BlockchainEvent> existing =
                    eventRepository.findByChainIdAndTransactionHashAndLogIndex(
                            chainId,
                            event.getTransactionHash(),
                            event.getLogIndex());

            if (existing.isPresent()) {
                BlockchainEvent stored = existing.get();

                if (Boolean.TRUE.equals(stored.getIslendi())
                        && stored.getBlockHash() != null
                        && !stored.getBlockHash().equalsIgnoreCase(
                        event.getBlockHash())) {

                    if (Boolean.TRUE.equals(stored.getCanonical())) {
                        stored.setCanonical(false);
                        eventRepository.save(stored);

                        logger.error(
                                "Previously processed blockchain event {} was observed in a different block hash. "
                                        + "Its donation and transaction records were left unchanged and require manual reconciliation. "
                                        + "Transaction hash: {}",
                                stored.getId(),
                                stored.getTransactionHash());
                    }

                    continue;
                }

                stored.setBlokNumarasi(event.getBlokNumarasi());
                stored.setBlockHash(event.getBlockHash());
                stored.setContractAddress(event.getContractAddress());
                stored.setEventVerisi(event.getEventVerisi());
                stored.setCanonical(true);

                if (stored.getBlockchainIslem() == null) {
                    islemRepository.findByTransactionHash(
                                    event.getTransactionHash())
                            .ifPresent(stored::setBlockchainIslem);
                }

                eventRepository.save(stored);

            } else {
                islemRepository.findByTransactionHash(
                                event.getTransactionHash())
                        .ifPresent(event::setBlockchainIslem);

                eventRepository.save(event);
            }
        }

        BlockchainEventTaramaDurumu cursor = cursorRepository
                .findById(chainId)
                .orElseGet(() -> {
                    BlockchainEventTaramaDurumu initial =
                            new BlockchainEventTaramaDurumu();
                    initial.setChainId(chainId);
                    initial.setSonTarananBlok(-1L);
                    return initial;
                });

        cursor.setSonTarananBlok(Math.max(
                cursor.getSonTarananBlok(),
                tarananSonBlok));

        cursorRepository.save(cursor);
    }

    @Override
    @Transactional
    public void canonicalDurumunuUzlastir(
            Long chainId, long blokNumarasi, String canonicalHash) {

        if (contractAddress == null || contractAddress.isBlank()) {
            return;
        }

        for (BlockchainEvent event : eventRepository
                .findByChainIdAndBlokNumarasiGreaterThanEqual(
                        chainId, blokNumarasi)) {

            if (event.getBlokNumarasi() == blokNumarasi
                    && Boolean.TRUE.equals(event.getCanonical())
                    && event.getBlockHash() != null
                    && !event.getBlockHash().equalsIgnoreCase(canonicalHash)) {

                event.setCanonical(false);
                eventRepository.save(event);

                if (Boolean.TRUE.equals(event.getIslendi())) {
                    logger.error(
                            "Reorg detected for previously processed blockchain event {}. "
                                    + "Donation and transaction records were not automatically changed; "
                                    + "manual reconciliation is required. Transaction hash: {}",
                            event.getId(),
                            event.getTransactionHash());
                } else {
                    logger.warn(
                            "Reorg detected for pending blockchain event {}; it was marked non-canonical.",
                            event.getId());
                }
            }
        }
    }

    private BlockchainEvent eventOlustur(Long chainId, Log log) {

        if (log.getTopics() == null || log.getTopics().size() != 3
                || log.getBlockNumber() == null
                || log.getLogIndex() == null
                || log.getTransactionHash() == null
                || log.getBlockHash() == null) {

            throw new IllegalArgumentException(
                    "BagisYapildi logunda zorunlu blockchain bilgileri eksik.");
        }

        List<Type> values = FunctionReturnDecoder.decode(
                log.getData(),
                BAGIS_YAPILDI_EVENT.getNonIndexedParameters());

        if (values.size() != 2) {
            throw new IllegalArgumentException(
                    "BagisYapildi event verisi çözümlenemedi.");
        }

        BigInteger campaignId = Numeric.toBigInt(log.getTopics().get(1));
        String donorAddress = "0x"
                + log.getTopics().get(2).substring(26);

        BigInteger amount = ((Uint256) values.get(0)).getValue();
        BigInteger timestamp = ((Uint256) values.get(1)).getValue();

        Map<String, String> decoded = new LinkedHashMap<>();
        decoded.put("kampanyaId", campaignId.toString());
        decoded.put("bagisciAdresi", donorAddress);
        decoded.put("tutarWei", amount.toString());
        decoded.put("zamanDamgasi", timestamp.toString());

        BlockchainEvent event = new BlockchainEvent();
        event.setChainId(chainId);
        event.setTransactionHash(log.getTransactionHash());
        event.setLogIndex(log.getLogIndex().longValueExact());
        event.setEventAdi("BagisYapildi");
        event.setBlokNumarasi(log.getBlockNumber().longValueExact());
        event.setBlockHash(log.getBlockHash());
        event.setContractAddress(log.getAddress());
        event.setCanonical(true);
        event.setIslendi(false);

        try {
            event.setEventVerisi(objectMapper.writeValueAsString(decoded));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(
                    "Blockchain event verisi JSON'a çevrilemedi.", e);
        }

        return event;
    }
}
