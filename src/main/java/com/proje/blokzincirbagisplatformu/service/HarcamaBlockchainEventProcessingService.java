package com.proje.blokzincirbagisplatformu.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proje.blokzincirbagisplatformu.model.BlockchainEvent;
import com.proje.blokzincirbagisplatformu.model.BlockchainIslem;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Harcama;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemTuru;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KanitBelgesiRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameter;
import org.web3j.protocol.core.methods.response.EthBlock;

import java.io.IOException;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;

@Service
public class HarcamaBlockchainEventProcessingService {

    private static final TypeReference<Map<String, String>> EVENT_DATA_TYPE =
            new TypeReference<>() {};

    private final BlockchainEventRepository eventRepository;
    private final BlockchainIslemRepository operationRepository;
    private final CuzdanRepository walletRepository;
    private final KanitBelgesiRepository evidenceRepository;
    private final Web3j web3j;
    private final ObjectMapper objectMapper;
    private final String contractAddress;
    private final int requiredConfirmations;

    public HarcamaBlockchainEventProcessingService(
            BlockchainEventRepository eventRepository,
            BlockchainIslemRepository operationRepository,
            CuzdanRepository walletRepository,
            KanitBelgesiRepository evidenceRepository,
            Web3j web3j,
            ObjectMapper objectMapper,
            @Value("${blockchain.expense-contract-address:}")
            String contractAddress,
            @Value("${blockchain.confirmations:12}")
            int requiredConfirmations) {
        this.eventRepository = eventRepository;
        this.operationRepository = operationRepository;
        this.walletRepository = walletRepository;
        this.evidenceRepository = evidenceRepository;
        this.web3j = web3j;
        this.objectMapper = objectMapper;
        this.contractAddress = contractAddress;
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

        BlockchainIslem operation = operationRepository
                .findByTransactionHash(event.getTransactionHash())
                .orElse(null);
        if (operation == null) {
            return false;
        }
        Harcama expense = validateOperation(event, operation);
        operation.setBlokNumarasi(event.getBlokNumarasi());
        operation.setBlokHash(event.getBlockHash());
        operation.setDurum(BlockchainIslemDurumu.ONAYLANDI);
        if (operation.getOnaylanmaTarihi() == null) {
            operation.setOnaylanmaTarihi(LocalDateTime.now());
        }
        event.setBlockchainIslem(operation);
        event.setIslendi(true);
        event.setIslenmeTarihi(LocalDateTime.now());
        operationRepository.save(operation);
        eventRepository.save(event);
        return true;
    }

    private void validateEvent(BlockchainEvent event) {
        if (!Objects.equals(
                event.getChainId(), HarcamaBlockchainService.SEPOLIA_CHAIN_ID)
                || !"ExpenseRecorded".equals(event.getEventAdi())
                || contractAddress == null
                || !contractAddress.matches("0x[0-9a-fA-F]{40}")
                || event.getContractAddress() == null
                || !contractAddress.equalsIgnoreCase(
                        event.getContractAddress())) {
            throw new IllegalArgumentException(
                    "Expense event chain, type, or contract address is invalid.");
        }
        if (event.getTransactionHash() == null
                || !event.getTransactionHash().matches("0x[0-9a-fA-F]{64}")
                || event.getBlokNumarasi() == null
                || event.getBlokNumarasi() < 0
                || event.getBlockHash() == null
                || !event.getBlockHash().matches("0x[0-9a-fA-F]{64}")) {
            throw new IllegalArgumentException(
                    "Expense event transaction or block reference is invalid.");
        }
    }

    private boolean hasRequiredConfirmations(BlockchainEvent event) {
        try {
            BigInteger chainId = web3j.ethChainId().send().getChainId();
            if (!BigInteger.valueOf(
                    HarcamaBlockchainService.SEPOLIA_CHAIN_ID)
                    .equals(chainId)) {
                throw new IllegalStateException(
                        "Expense event RPC is not connected to Sepolia.");
            }
            BigInteger latestBlock = web3j.ethBlockNumber()
                    .send().getBlockNumber();
            BigInteger eventBlock = BigInteger.valueOf(
                    event.getBlokNumarasi());
            if (latestBlock == null || latestBlock.compareTo(eventBlock) < 0) {
                return false;
            }
            BigInteger confirmations = latestBlock.subtract(eventBlock)
                    .add(BigInteger.ONE);
            if (confirmations.compareTo(
                    BigInteger.valueOf(requiredConfirmations)) < 0) {
                return false;
            }
            EthBlock response = web3j.ethGetBlockByNumber(
                    DefaultBlockParameter.valueOf(eventBlock), false)
                    .send();
            EthBlock.Block canonicalBlock = response.getBlock();
            return canonicalBlock != null
                    && canonicalBlock.getHash() != null
                    && canonicalBlock.getHash().equalsIgnoreCase(
                            event.getBlockHash());
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not verify expense event finality.",
                    exception);
        }
    }

    private Harcama validateOperation(
            BlockchainEvent event, BlockchainIslem operation) {
        if (operation.getIslemTuru() != BlockchainIslemTuru.HARCAMA
                || operation.getChainId() == null
                || !operation.getChainId().equals(event.getChainId())
                || operation.getDurum() != BlockchainIslemDurumu.BEKLEMEDE
                || operation.getHarcama() == null
                || operation.getTransactionHash() == null
                || !operation.getTransactionHash().equalsIgnoreCase(
                        event.getTransactionHash())
                || operation.getAliciAdres() == null
                || !contractAddress.equalsIgnoreCase(
                        operation.getAliciAdres())
                || (operation.getBlokNumarasi() != null
                        && !operation.getBlokNumarasi().equals(
                                event.getBlokNumarasi()))
                || (operation.getBlokHash() != null
                        && !operation.getBlokHash().equalsIgnoreCase(
                                event.getBlockHash()))) {
            throw new IllegalArgumentException(
                    "Expense event has no compatible pending database operation.");
        }
        Harcama expense = operation.getHarcama();
        if (expense.getDurum()
                != com.proje.blokzincirbagisplatformu.model.enums.HarcamaDurumu.ONAYLANDI
                || !"ETH".equalsIgnoreCase(expense.getParaBirimi())) {
            throw new IllegalArgumentException(
                    "Expense is not in an approved ETH-denominated state.");
        }
        Map<String, String> data;
        try {
            data = objectMapper.readValue(
                    event.getEventVerisi(), EVENT_DATA_TYPE);
        } catch (Exception exception) {
            throw new IllegalArgumentException(
                    "Expense event payload is invalid.", exception);
        }

        BigInteger expenseId = positiveValue(data, "expenseId");
        BigInteger campaignId = positiveValue(data, "campaignId");
        BigInteger institutionId = positiveValue(data, "institutionId");
        BigInteger amountWei = positiveValue(data, "amountWei");
        positiveValue(data, "recordedAt");
        String recipient = requiredAddress(data, "recipient");
        String proposer = requiredAddress(data, "proposer");
        String approver = requiredAddress(data, "approver");
        String evidenceHash = data.get("evidenceHash");
        if (evidenceHash == null
                || !evidenceHash.matches("0x[0-9a-fA-F]{64}")) {
            throw new IllegalArgumentException(
                    "Expense event evidence hash is invalid.");
        }
        if (!expenseId.equals(BigInteger.valueOf(expense.getId()))
                || expense.getKampanya() == null
                || expense.getKampanya().getKurum() == null
                || !campaignId.equals(BigInteger.valueOf(
                        expense.getKampanya().getId()))
                || !institutionId.equals(BigInteger.valueOf(
                        expense.getKampanya().getKurum().getId()))) {
            throw new IllegalArgumentException(
                    "Expense event identifiers do not match the database record.");
        }
        BigInteger expectedAmount =
                HarcamaBlockchainService.amountToWei(expense);
        if (!expectedAmount.equals(amountWei)
                || operation.getTutar() == null
                || operation.getTutar().compareTo(expense.getTutar()) != 0) {
            throw new IllegalArgumentException(
                    "Expense event amount does not match the database.");
        }
        if (expense.getTedarikci() == null
                || expense.getTedarikci().getCuzdanAdresi() == null
                || !recipient.equalsIgnoreCase(
                        expense.getTedarikci().getCuzdanAdresi())) {
            throw new IllegalArgumentException(
                    "Expense event recipient does not match the supplier.");
        }
        String expectedEvidence = "0x" + evidenceRepository
                .findFirstByHarcama_IdOrderByIdAsc(expense.getId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Database expense has no evidence document."))
                .getDosyaHash();
        if (!expectedEvidence.matches("0x[0-9a-fA-F]{64}")) {
            throw new IllegalArgumentException(
                    "Database expense evidence hash is malformed.");
        }
        if (!expectedEvidence.equalsIgnoreCase(evidenceHash)) {
            throw new IllegalArgumentException(
                    "Expense event evidence hash does not match the document.");
        }
        if (operation.getGonderenAdres() == null
                || !approver.equalsIgnoreCase(
                        operation.getGonderenAdres())
                || proposer.equalsIgnoreCase(approver)) {
            throw new AccessDeniedException(
                    "Expense event signer does not match the registered approver.");
        }
        validateWalletRole(proposer, expense, KullaniciRol.KURUM_YONETICISI);
        validateWalletRole(approver, expense, KullaniciRol.SISTEM_YONETICISI);
        return expense;
    }

    private void validateWalletRole(
            String address, Harcama expense, KullaniciRol expectedRole) {
        Cuzdan wallet = walletRepository
                .findByCuzdanAdresiIgnoreCase(address)
                .orElseThrow(() -> new AccessDeniedException(
                        "Expense event signer wallet is not registered."));
        Kullanici user = wallet.getKullanici();
        if (wallet.getDurum() != CuzdanDurumu.DOGRULANDI
                || user == null
                || user.getHesapDurumu() != HesapDurumu.AKTIF
                || user.getRol() != expectedRole) {
            throw new AccessDeniedException(
                    "Expense event signer does not have the required active role.");
        }
        if (expectedRole == KullaniciRol.KURUM_YONETICISI
                && (user.getKurum() == null
                || expense.getKampanya().getKurum() == null
                || !user.getKurum().getId().equals(
                        expense.getKampanya().getKurum().getId()))) {
            throw new AccessDeniedException(
                    "Expense proposer is not a manager of the campaign institution.");
        }
    }

    private BigInteger positiveValue(
            Map<String, String> data, String field) {
        try {
            BigInteger value = new BigInteger(data.get(field));
            if (value.signum() <= 0) {
                throw new NumberFormatException();
            }
            return value;
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException(
                    "Expense event field is invalid: " + field,
                    exception);
        }
    }

    private String requiredAddress(Map<String, String> data, String field) {
        String value = data.get(field);
        if (value == null || !value.matches("0x[0-9a-fA-F]{40}")) {
            throw new IllegalArgumentException(
                    "Expense event address is invalid: " + field);
        }
        return value;
    }
}
