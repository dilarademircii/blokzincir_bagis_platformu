package com.proje.blokzincirbagisplatformu.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proje.blokzincirbagisplatformu.model.BlockchainEvent;
import com.proje.blokzincirbagisplatformu.model.BlockchainExpenseScanCursor;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainExpenseScanCursorRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import com.proje.blokzincirbagisplatformu.service.HarcamaBlockchainService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.web3j.abi.EventEncoder;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.protocol.core.methods.response.Log;
import org.web3j.utils.Numeric;

import java.math.BigInteger;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HarcamaBlockchainEventIngestionServiceTest {

    private static final long CHAIN_ID =
            HarcamaBlockchainService.SEPOLIA_CHAIN_ID;
    private static final String CONTRACT =
            "0x1111111111111111111111111111111111111111";
    private static final String OTHER_CONTRACT =
            "0xeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee";
    private static final String TX = "0x" + "a".repeat(64);
    private static final String BLOCK_HASH = "0x" + "b".repeat(64);
    private static final String EVIDENCE_HASH = "c".repeat(64);

    @Mock
    private BlockchainEventRepository eventRepository;
    @Mock
    private BlockchainExpenseScanCursorRepository cursorRepository;
    @Mock
    private BlockchainIslemRepository operationRepository;

    private HarcamaBlockchainEventIngestionService service;

    @BeforeEach
    void setUp() {
        service = new HarcamaBlockchainEventIngestionService(
                eventRepository,
                cursorRepository,
                operationRepository,
                new ObjectMapper(),
                CONTRACT);
        lenient().when(eventRepository.findByChainIdAndTransactionHashAndLogIndex(
                CHAIN_ID, TX, 3L)).thenReturn(Optional.empty());
        lenient().when(operationRepository.findByTransactionHash(TX))
                .thenReturn(Optional.empty());
        lenient().when(cursorRepository.findById(CHAIN_ID))
                .thenReturn(Optional.empty());
    }

    @Test
    void validExpenseLogIsStoredWithItsContractAndDecodedPayload() throws Exception {
        service.saveAndAdvance(CHAIN_ID, List.of(log(CONTRACT)), 250L);

        ArgumentCaptor<BlockchainEvent> eventCaptor =
                ArgumentCaptor.forClass(BlockchainEvent.class);
        verify(eventRepository).save(eventCaptor.capture());
        BlockchainEvent event = eventCaptor.getValue();
        assertEquals("ExpenseRecorded", event.getEventAdi());
        assertEquals(CONTRACT, event.getContractAddress());
        assertEquals(100L, event.getBlokNumarasi());
        assertEquals(BLOCK_HASH, event.getBlockHash());
        assertFalse(event.getIslendi());
        assertTrue(event.getEventVerisi().contains("\"expenseId\":\"7\""));
        verify(cursorRepository).save(argThat(cursor ->
                cursor.getLastScannedBlock() == 250L));
    }

    @Test
    void wrongContractAddressIsNotSaved() {
        service.saveAndAdvance(CHAIN_ID, List.of(log(OTHER_CONTRACT)), 250L);

        verify(eventRepository, never()).save(any(BlockchainEvent.class));
        verify(cursorRepository).save(any(BlockchainExpenseScanCursor.class));
    }

    @Test
    void previouslyProcessedEventWithChangedBlockHashIsMarkedNonCanonical() {
        BlockchainEvent stored = new BlockchainEvent();
        stored.setId(5L);
        stored.setChainId(CHAIN_ID);
        stored.setTransactionHash(TX);
        stored.setLogIndex(3L);
        stored.setEventAdi("ExpenseRecorded");
        stored.setBlokNumarasi(99L);
        stored.setBlockHash("0x" + "d".repeat(64));
        stored.setCanonical(true);
        stored.setIslendi(true);
        when(eventRepository.findByChainIdAndTransactionHashAndLogIndex(
                CHAIN_ID, TX, 3L)).thenReturn(Optional.of(stored));

        service.saveAndAdvance(CHAIN_ID, List.of(log(CONTRACT)), 250L);

        assertFalse(stored.getCanonical());
        assertEquals("0x" + "d".repeat(64), stored.getBlockHash());
        verify(eventRepository).save(stored);
        verify(operationRepository, never()).findByTransactionHash(TX);
    }

    private Log log(String address) {
        Log log = new Log();
        log.setAddress(address);
        log.setTopics(List.of(
                EventEncoder.encode(
                        HarcamaBlockchainService.expenseRecordedEvent()),
                topic(BigInteger.valueOf(7)),
                topic(BigInteger.valueOf(11)),
                addressTopic("0x4444444444444444444444444444444444444444")));
        log.setData(FunctionEncoder.encodeConstructor(List.of(
                new Uint256(BigInteger.valueOf(33)),
                new Uint256(BigInteger.valueOf(1_500_000_000_000_000L)),
                new Bytes32(Numeric.hexStringToByteArray(
                        "0x" + EVIDENCE_HASH)),
                new Address("0x3333333333333333333333333333333333333333"),
                new Address("0x2222222222222222222222222222222222222222"),
                new Uint256(BigInteger.valueOf(1000)))));
        log.setTransactionHash(TX);
        log.setBlockNumber("0x64");
        log.setBlockHash(BLOCK_HASH);
        log.setLogIndex("0x3");
        log.setRemoved(false);
        return log;
    }

    private String topic(BigInteger value) {
        return "0x" + String.format("%064x", value);
    }

    private String addressTopic(String address) {
        return "0x" + "0".repeat(24) + address.substring(2);
    }
}
