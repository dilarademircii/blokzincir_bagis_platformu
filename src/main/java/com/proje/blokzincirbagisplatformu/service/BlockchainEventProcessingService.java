package com.proje.blokzincirbagisplatformu.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proje.blokzincirbagisplatformu.model.Bagis;
import com.proje.blokzincirbagisplatformu.model.BlockchainEvent;
import com.proje.blokzincirbagisplatformu.model.BlockchainIslem;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemTuru;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.web3j.protocol.Web3j;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;

@Service
public class BlockchainEventProcessingService {

    private static final long SEPOLIA_CHAIN_ID = 11155111L;
    private static final BigDecimal WEI_PER_ETH =
            new BigDecimal("1000000000000000000");
    private static final TypeReference<Map<String, String>> EVENT_DATA_TYPE =
            new TypeReference<>() {};

    private final BlockchainEventRepository eventRepository;
    private final BlockchainIslemRepository islemRepository;
    private final ObjectMapper objectMapper;
    private final String contractAddress;
    private final Web3j web3j;
    private final int requiredConfirmations;

    public BlockchainEventProcessingService(
            BlockchainEventRepository eventRepository,
            BlockchainIslemRepository islemRepository,
            ObjectMapper objectMapper,
            @Value("${blockchain.contract-address}") String contractAddress,
            Web3j web3j,
            @Value("${blockchain.confirmations:12}") int requiredConfirmations) {
        this.eventRepository = eventRepository;
        this.islemRepository = islemRepository;
        this.objectMapper = objectMapper;
        this.contractAddress = contractAddress;
        this.web3j = web3j;
        this.requiredConfirmations = requiredConfirmations;
        if (requiredConfirmations < 1) {
            throw new IllegalArgumentException(
                    "Blockchain confirmation count must be positive.");
        }
    }

    @Transactional
    public boolean process(Long eventId) {
        BlockchainEvent event = eventRepository
                .islenmemisEventiKilitle(eventId)
                .orElse(null);
        if (event == null || !Boolean.TRUE.equals(event.getCanonical())) {
            return false;
        }

        validateEvent(event);
        if (!hasRequiredConfirmations(event)) {
            return false;
        }
        BlockchainIslem islem = islemRepository
                .findByTransactionHash(event.getTransactionHash())
                .orElse(null);
        if (islem == null) {
            return false;
        }

        Bagis bagis = validateOperation(event, islem);
        if (islem.getBlokNumarasi() != null
                && !islem.getBlokNumarasi().equals(event.getBlokNumarasi())) {
            throw new IllegalArgumentException(
                    "Event block number does not match its transaction.");
        }
        if (islem.getBlokHash() != null
                && !islem.getBlokHash().equalsIgnoreCase(event.getBlockHash())) {
            throw new IllegalArgumentException(
                    "Event block hash does not match its transaction.");
        }
        if (bagis.getDurum() == null) {
            throw new IllegalArgumentException(
                    "Donation has no valid processing status.");
        }

        islem.setBlokNumarasi(event.getBlokNumarasi());
        islem.setBlokHash(event.getBlockHash());
        event.setBlockchainIslem(islem);
        event.setIslendi(true);
        event.setIslenmeTarihi(LocalDateTime.now());
        islemRepository.save(islem);
        eventRepository.save(event);
        return true;
    }

    private void validateEvent(BlockchainEvent event) {
        if (event.getChainId() == null || event.getChainId() != SEPOLIA_CHAIN_ID) {
            throw new IllegalArgumentException(
                    "Event is not from the configured Sepolia chain.");
        }
        if (!"BagisYapildi".equals(event.getEventAdi())) {
            throw new IllegalArgumentException("Unsupported blockchain event.");
        }
        if (contractAddress == null || contractAddress.isBlank()
                || event.getContractAddress() == null
                || !contractAddress.equalsIgnoreCase(
                        event.getContractAddress())) {
            throw new IllegalArgumentException(
                    "Event contract address does not match configuration.");
        }
        if (event.getTransactionHash() == null
                || !event.getTransactionHash().matches("0x[0-9a-fA-F]{64}")
                || event.getBlokNumarasi() == null
                || event.getBlokNumarasi() < 0
                || event.getBlockHash() == null
                || !event.getBlockHash().matches("0x[0-9a-fA-F]{64}")) {
            throw new IllegalArgumentException(
                    "Event transaction or block hash is invalid.");
        }
    }

    private boolean hasRequiredConfirmations(BlockchainEvent event) {
        try {
            BigInteger chainId = web3j.ethChainId().send().getChainId();
            if (!BigInteger.valueOf(SEPOLIA_CHAIN_ID).equals(chainId)) {
                throw new IllegalStateException(
                        "Blockchain RPC is not connected to Sepolia.");
            }
            BigInteger latestBlock = web3j.ethBlockNumber()
                    .send().getBlockNumber();
            if (latestBlock == null || latestBlock.signum() < 0) {
                throw new IllegalStateException(
                        "Blockchain RPC returned an invalid latest block.");
            }
            BigInteger confirmations = latestBlock
                    .subtract(BigInteger.valueOf(event.getBlokNumarasi()))
                    .add(BigInteger.ONE);
            return confirmations.compareTo(
                    BigInteger.valueOf(requiredConfirmations)) >= 0;
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not verify blockchain event confirmations.",
                    exception);
        }
    }

    private Bagis validateOperation(
            BlockchainEvent event, BlockchainIslem islem) {
        if (islem.getIslemTuru() != BlockchainIslemTuru.BAGIS
                || islem.getChainId() == null
                || !Objects.equals(islem.getChainId(), event.getChainId())
                || islem.getDurum() == BlockchainIslemDurumu.BASARISIZ
                || islem.getBagis() == null) {
            throw new IllegalArgumentException(
                    "Blockchain event has no compatible pending donation.");
        }

        Bagis bagis = islem.getBagis();
        Map<String, String> data;
        try {
            data = objectMapper.readValue(
                    event.getEventVerisi(), EVENT_DATA_TYPE);
        } catch (Exception exception) {
            throw new IllegalArgumentException(
                    "Blockchain event payload is invalid.", exception);
        }

        BigInteger campaignId = parsePositiveInteger(data, "kampanyaId");
        BigInteger amountWei = parsePositiveInteger(data, "tutarWei");
        parsePositiveInteger(data, "zamanDamgasi");
        String donorAddress = data.get("bagisciAdresi");
        if (donorAddress == null
                || !donorAddress.matches("0x[0-9a-fA-F]{40}")) {
            throw new IllegalArgumentException(
                    "Blockchain event donor address is invalid.");
        }
        if (bagis.getKampanya() == null || bagis.getKampanya().getId() == null
                || !campaignId.equals(BigInteger.valueOf(
                        bagis.getKampanya().getId()))) {
            throw new IllegalArgumentException(
                    "Blockchain event campaign does not match donation.");
        }
        if (bagis.getCuzdan() == null
                || !donorAddress.equalsIgnoreCase(
                        bagis.getCuzdan().getCuzdanAdresi())
                || islem.getGonderenAdres() == null
                || !donorAddress.equalsIgnoreCase(islem.getGonderenAdres())) {
            throw new IllegalArgumentException(
                    "Blockchain event donor does not match donation.");
        }
        if (islem.getAliciAdres() == null
                || !contractAddress.equalsIgnoreCase(islem.getAliciAdres())) {
            throw new IllegalArgumentException(
                    "Blockchain transaction target does not match contract.");
        }
        if (bagis.getTutar() == null
                || !bagis.getTutar().multiply(WEI_PER_ETH)
                .toBigIntegerExact().equals(amountWei)
                || islem.getTutar() == null
                || islem.getTutar().compareTo(bagis.getTutar()) != 0) {
            throw new IllegalArgumentException(
                    "Blockchain event amount does not match donation.");
        }
        return bagis;
    }

    private BigInteger parsePositiveInteger(
            Map<String, String> data, String field) {
        try {
            BigInteger value = new BigInteger(data.get(field));
            if (value.signum() <= 0) {
                throw new NumberFormatException();
            }
            return value;
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException(
                    "Blockchain event field is invalid: " + field,
                    exception);
        }
    }
}
