package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.model.BlockchainEvent;
import com.proje.blokzincirbagisplatformu.model.BlockchainExpenseScanCursor;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainExpenseScanCursorRepository;
import com.proje.blokzincirbagisplatformu.service.impl.HarcamaBlockchainEventIngestionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.web3j.abi.EventEncoder;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameter;
import org.web3j.protocol.core.methods.request.EthFilter;
import org.web3j.protocol.core.methods.response.EthBlock;
import org.web3j.protocol.core.methods.response.EthLog;
import org.web3j.protocol.core.methods.response.Log;

import java.io.IOException;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class HarcamaBlockchainEventListener {

    private static final Logger logger =
            LoggerFactory.getLogger(HarcamaBlockchainEventListener.class);
    private final Web3j web3j;
    private final HarcamaBlockchainEventIngestionService ingestionService;
    private final BlockchainEventRepository eventRepository;
    private final BlockchainExpenseScanCursorRepository cursorRepository;
    private final String contractAddress;
    private final long startBlock;
    private final int chunkSize;
    private final int confirmations;
    private final int reorgLookback;

    public HarcamaBlockchainEventListener(
            Web3j web3j,
            HarcamaBlockchainEventIngestionService ingestionService,
            BlockchainEventRepository eventRepository,
            BlockchainExpenseScanCursorRepository cursorRepository,
            @Value("${blockchain.expense-contract-address:}")
            String contractAddress,
            @Value("${blockchain.expense-event-scan-start-block:0}")
            long startBlock,
            @Value("${blockchain.event-scan-chunk-size:1000}")
            int chunkSize,
            @Value("${blockchain.confirmations:12}") int confirmations) {
        this.web3j = web3j;
        this.ingestionService = ingestionService;
        this.eventRepository = eventRepository;
        this.cursorRepository = cursorRepository;
        this.contractAddress = contractAddress;
        this.startBlock = startBlock;
        this.chunkSize = chunkSize;
        this.confirmations = confirmations;
        this.reorgLookback = confirmations + 2;
        if (startBlock < 0 || chunkSize < 1 || confirmations < 1) {
            throw new IllegalArgumentException(
                    "Expense event scan configuration is invalid.");
        }
    }

    @Scheduled(
            fixedDelayString =
                    "${blockchain.event-scan-interval-ms:30000}")
    public void scanExpenseEvents() {
        if (contractAddress == null || contractAddress.isBlank()) {
            return;
        }
        if (!contractAddress.matches("0x[0-9a-fA-F]{40}")) {
            logger.error(
                    "Expense event scan is disabled because its contract address is invalid.");
            return;
        }
        try {
            BigInteger chainId = web3j.ethChainId().send().getChainId();
            if (!BigInteger.valueOf(
                    HarcamaBlockchainService.SEPOLIA_CHAIN_ID)
                    .equals(chainId)) {
                logger.error(
                        "Expense event scan RPC is not connected to Sepolia.");
                return;
            }
            BigInteger latestBlock = web3j.ethBlockNumber()
                    .send().getBlockNumber();
            if (latestBlock == null || latestBlock.signum() < 0) {
                logger.warn(
                        "Expense event scan received an invalid latest block.");
                return;
            }
            reorgCheck(latestBlock.longValueExact());
            long cursor = cursorRepository
                    .findById(HarcamaBlockchainService.SEPOLIA_CHAIN_ID)
                    .map(BlockchainExpenseScanCursor::getLastScannedBlock)
                    .orElse(startBlock - 1);
            long from = cursor < startBlock
                    ? startBlock
                    : Math.max(startBlock, cursor - reorgLookback + 1L);
            if (from > latestBlock.longValueExact()) {
                return;
            }
            long to = Math.min(latestBlock.longValueExact(),
                    Math.max(from + chunkSize - 1L, cursor + 1L));
            EthFilter filter = new EthFilter(
                    DefaultBlockParameter.valueOf(BigInteger.valueOf(from)),
                    DefaultBlockParameter.valueOf(BigInteger.valueOf(to)),
                    contractAddress);
            filter.addOptionalTopics(EventEncoder.encode(
                    HarcamaBlockchainService.expenseRecordedEvent()));
            EthLog response = web3j.ethGetLogs(filter).send();
            if (response.hasError()) {
                throw new IOException(
                        "Expense event log query failed: "
                                + response.getError().getMessage());
            }
            List<Log> logs = response.getLogs().stream()
                    .map(EthLog.LogResult::get)
                    .filter(Log.class::isInstance)
                    .map(Log.class::cast)
                    .toList();
            ingestionService.saveAndAdvance(
                    HarcamaBlockchainService.SEPOLIA_CHAIN_ID, logs, to);
        } catch (IOException | ArithmeticException exception) {
            logger.warn(
                    "Expense event scan was deferred; its cursor was not advanced.",
                    exception);
        } catch (RuntimeException exception) {
            logger.error(
                    "Expense event scan failed; its cursor was not advanced.",
                    exception);
        }
    }

    private void reorgCheck(long latestBlock) throws IOException {
        long minimumBlock = Math.max(
                startBlock, latestBlock - confirmations - 1L);
        List<BlockchainEvent> events = eventRepository
                .findByChainIdAndBlokNumarasiGreaterThanEqual(
                        HarcamaBlockchainService.SEPOLIA_CHAIN_ID,
                        minimumBlock);
        Map<Long, String> canonicalHashes = new HashMap<>();
        for (BlockchainEvent event : events) {
            if (!"ExpenseRecorded".equals(event.getEventAdi())) {
                continue;
            }
            String canonicalHash = canonicalHashes.get(
                    event.getBlokNumarasi());
            if (canonicalHash == null) {
                EthBlock response = web3j.ethGetBlockByNumber(
                        DefaultBlockParameter.valueOf(BigInteger.valueOf(
                                event.getBlokNumarasi())),
                        false).send();
                EthBlock.Block block = response.getBlock();
                if (block == null || block.getHash() == null) {
                    continue;
                }
                canonicalHash = block.getHash();
                canonicalHashes.put(event.getBlokNumarasi(), canonicalHash);
            }
            ingestionService.reconcileCanonicalBlock(
                    HarcamaBlockchainService.SEPOLIA_CHAIN_ID,
                    event.getBlokNumarasi(),
                    canonicalHash);
        }
    }
}
