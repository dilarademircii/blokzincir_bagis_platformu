package com.proje.blokzincirbagisplatformu.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proje.blokzincirbagisplatformu.model.BlockchainEvent;
import com.proje.blokzincirbagisplatformu.model.BlockchainExpenseScanCursor;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainExpenseScanCursorRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import com.proje.blokzincirbagisplatformu.service.HarcamaBlockchainService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.web3j.abi.EventEncoder;
import org.web3j.abi.FunctionReturnDecoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.protocol.core.methods.response.Log;
import org.web3j.utils.Numeric;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class HarcamaBlockchainEventIngestionService {

    private static final Logger logger =
            LoggerFactory.getLogger(HarcamaBlockchainEventIngestionService.class);
    private final BlockchainEventRepository eventRepository;
    private final BlockchainExpenseScanCursorRepository cursorRepository;
    private final BlockchainIslemRepository operationRepository;
    private final ObjectMapper objectMapper;
    private final String contractAddress;

    public HarcamaBlockchainEventIngestionService(
            BlockchainEventRepository eventRepository,
            BlockchainExpenseScanCursorRepository cursorRepository,
            BlockchainIslemRepository operationRepository,
            ObjectMapper objectMapper,
            @Value("${blockchain.expense-contract-address:}")
            String contractAddress) {
        this.eventRepository = eventRepository;
        this.cursorRepository = cursorRepository;
        this.operationRepository = operationRepository;
        this.objectMapper = objectMapper;
        this.contractAddress = contractAddress;
    }

    @Transactional
    public void saveAndAdvance(
            Long chainId, List<Log> logs, long scannedThroughBlock) {
        String signature = EventEncoder.encode(
                HarcamaBlockchainService.expenseRecordedEvent());
        for (Log log : logs) {
            if (log.getTopics() == null || log.getTopics().isEmpty()
                    || !signature.equalsIgnoreCase(log.getTopics().get(0))) {
                continue;
            }
            if (log.isRemoved()) {
                logger.warn("Ignoring removed ExpenseRecorded log.");
                continue;
            }
            if (log.getAddress() == null
                    || !log.getAddress().matches("0x[0-9a-fA-F]{40}")
                    || contractAddress == null
                    || !contractAddress.equalsIgnoreCase(log.getAddress())) {
                logger.warn(
                        "Ignoring ExpenseRecorded log from an unexpected contract.");
                continue;
            }

            BlockchainEvent candidate = createEvent(chainId, log);
            Optional<BlockchainEvent> existing = eventRepository
                    .findByChainIdAndTransactionHashAndLogIndex(
                            chainId,
                            candidate.getTransactionHash(),
                            candidate.getLogIndex());
            if (existing.isEmpty()) {
                operationRepository.findByTransactionHash(
                                candidate.getTransactionHash())
                        .ifPresent(candidate::setBlockchainIslem);
                eventRepository.save(candidate);
                continue;
            }

            BlockchainEvent stored = existing.get();
            if (Boolean.TRUE.equals(stored.getIslendi())
                    && stored.getBlockHash() != null
                    && !stored.getBlockHash().equalsIgnoreCase(
                            candidate.getBlockHash())) {
                stored.setCanonical(false);
                eventRepository.save(stored);
                logger.error(
                        "Reorg detected for processed expense event {}. "
                                + "Expense and transaction records were left unchanged; "
                                + "manual reconciliation is required.",
                        stored.getId());
                continue;
            }
            stored.setBlokNumarasi(candidate.getBlokNumarasi());
            stored.setBlockHash(candidate.getBlockHash());
            stored.setContractAddress(candidate.getContractAddress());
            stored.setEventVerisi(candidate.getEventVerisi());
            stored.setCanonical(true);
            if (stored.getBlockchainIslem() == null) {
                operationRepository.findByTransactionHash(
                                candidate.getTransactionHash())
                        .ifPresent(stored::setBlockchainIslem);
            }
            eventRepository.save(stored);
        }

        BlockchainExpenseScanCursor cursor = cursorRepository
                .findById(chainId)
                .orElseGet(() -> {
                    BlockchainExpenseScanCursor initial =
                            new BlockchainExpenseScanCursor();
                    initial.setChainId(chainId);
                    initial.setLastScannedBlock(-1L);
                    return initial;
                });
        cursor.setLastScannedBlock(Math.max(
                cursor.getLastScannedBlock(), scannedThroughBlock));
        cursorRepository.save(cursor);
    }

    @Transactional
    public void reconcileCanonicalBlock(
            Long chainId, long blockNumber, String canonicalHash) {
        for (BlockchainEvent event : eventRepository
                .findByChainIdAndBlokNumarasiGreaterThanEqual(
                        chainId, blockNumber)) {
            if (event.getBlokNumarasi() != blockNumber
                    || !"ExpenseRecorded".equals(event.getEventAdi())
                    || !Boolean.TRUE.equals(event.getCanonical())
                    || event.getBlockHash() == null
                    || event.getBlockHash().equalsIgnoreCase(canonicalHash)) {
                continue;
            }
            event.setCanonical(false);
            eventRepository.save(event);
            if (Boolean.TRUE.equals(event.getIslendi())) {
                logger.error(
                        "Reorg detected for processed expense event {}. "
                                + "Database expense state was not rolled back; manual reconciliation is required.",
                        event.getId());
            } else {
                logger.warn(
                        "Reorg detected for pending expense event {}; it was marked non-canonical.",
                        event.getId());
            }
        }
    }

    private BlockchainEvent createEvent(Long chainId, Log log) {
        if (log.getTopics().size() != 4
                || log.getBlockNumber() == null
                || log.getLogIndex() == null
                || log.getTransactionHash() == null
                || log.getBlockHash() == null) {
            throw new IllegalArgumentException(
                    "ExpenseRecorded log is missing required chain fields.");
        }
        List<Type> values = FunctionReturnDecoder.decode(
                log.getData(),
                HarcamaBlockchainService.expenseRecordedEvent()
                        .getNonIndexedParameters());
        if (values.size() != 6) {
            throw new IllegalArgumentException(
                    "ExpenseRecorded event data is malformed.");
        }
        Map<String, String> data = new LinkedHashMap<>();
        data.put("expenseId", Numeric.toBigInt(
                log.getTopics().get(1)).toString());
        data.put("campaignId", Numeric.toBigInt(
                log.getTopics().get(2)).toString());
        data.put("recipient", "0x"
                + log.getTopics().get(3).substring(26));
        data.put("institutionId",
                ((Uint256) values.get(0)).getValue().toString());
        data.put("amountWei", ((Uint256) values.get(1)).getValue().toString());
        data.put("evidenceHash", Numeric.toHexString(
                ((Bytes32) values.get(2)).getValue()));
        data.put("proposer", ((Address) values.get(3)).getValue());
        data.put("approver", ((Address) values.get(4)).getValue());
        data.put("recordedAt", ((Uint256) values.get(5)).getValue().toString());

        BlockchainEvent event = new BlockchainEvent();
        event.setChainId(chainId);
        event.setTransactionHash(log.getTransactionHash().toLowerCase());
        event.setLogIndex(log.getLogIndex().longValueExact());
        event.setEventAdi("ExpenseRecorded");
        event.setBlokNumarasi(log.getBlockNumber().longValueExact());
        event.setBlockHash(log.getBlockHash());
        event.setContractAddress(log.getAddress());
        event.setCanonical(true);
        event.setIslendi(false);
        try {
            event.setEventVerisi(objectMapper.writeValueAsString(data));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Expense event payload could not be serialized.",
                    exception);
        }
        return event;
    }
}
