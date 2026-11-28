package com.proje.blokzincirbagisplatformu.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proje.blokzincirbagisplatformu.model.BlockchainEvent;
import com.proje.blokzincirbagisplatformu.model.BlockchainEventTaramaDurumu;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventTaramaDurumuRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.web3j.abi.EventEncoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Event;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.protocol.core.methods.response.Log;
import org.web3j.utils.Numeric;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class BlockchainEventIngestionServiceImplTest {

    private static final long CHAIN_ID = 11155111L;
    private static final String BAGIS_YAPILDI_TOPIC =
            "0xfd1996b6d4813524a980dcc552786f997cc7574f6f45df84cf96778e3e6f5d48";
    private BlockchainEventRepository eventRepository;
    private BlockchainEventTaramaDurumuRepository cursorRepository;
    private BlockchainIslemRepository islemRepository;
    private BlockchainEventIngestionServiceImpl service;

    @BeforeEach
    void setUp() {
        eventRepository = mock(BlockchainEventRepository.class);
        cursorRepository = mock(
                BlockchainEventTaramaDurumuRepository.class);
        islemRepository = mock(BlockchainIslemRepository.class);
        service = new BlockchainEventIngestionServiceImpl(
                eventRepository, cursorRepository, islemRepository,
                new ObjectMapper());
    }

    @Test
    void decodesDonationEventAndStoresRawChainMetadata() {
        assertEquals(BAGIS_YAPILDI_TOPIC,
                EventEncoder.encode(bagisYapildiEvent()));
        when(eventRepository
                .findByChainIdAndTransactionHashAndLogIndex(
                        CHAIN_ID, "0xtx", 3L))
                .thenReturn(Optional.empty());
        when(islemRepository.findByTransactionHash("0xtx"))
                .thenReturn(Optional.empty());
        when(cursorRepository.findById(CHAIN_ID))
                .thenReturn(Optional.empty());
        when(eventRepository.save(any(BlockchainEvent.class)))
                .thenAnswer(call -> call.getArgument(0));
        when(cursorRepository.save(any(BlockchainEventTaramaDurumu.class)))
                .thenAnswer(call -> call.getArgument(0));

        service.kaydetVeIlerle(CHAIN_ID, List.of(eventLog()), 120L);

        var eventCaptor = org.mockito.ArgumentCaptor.forClass(
                BlockchainEvent.class);
        verify(eventRepository).save(eventCaptor.capture());
        BlockchainEvent event = eventCaptor.getValue();
        assertEquals(CHAIN_ID, event.getChainId());
        assertEquals("0xtx", event.getTransactionHash());
        assertEquals(3L, event.getLogIndex());
        assertEquals(123L, event.getBlokNumarasi());
        assertEquals("0xblock", event.getBlockHash());
        assertEquals("0xcontract", event.getContractAddress());
        assertEquals("BagisYapildi", event.getEventAdi());
        assertEquals(false, event.getIslendi());
        assertEquals(true, event.getCanonical());
        org.assertj.core.api.Assertions.assertThat(event.getEventVerisi())
                .contains("\"kampanyaId\":\"4\"")
                .contains("\"bagisciAdresi\":\"0x1111111111111111111111111111111111111111\"")
                .contains("\"tutarWei\":\"250000000000000000\"")
                .contains("\"zamanDamgasi\":\"1700000000\"");

        verify(cursorRepository).save(argThat(cursor ->
                cursor.getChainId().equals(CHAIN_ID)
                        && cursor.getSonTarananBlok() == 120L));
    }

    @Test
    void repeatedLogUpdatesExistingEventInsteadOfCreatingAnother() {
        BlockchainEvent stored = new BlockchainEvent();
        stored.setChainId(CHAIN_ID);
        stored.setTransactionHash("0xtx");
        stored.setLogIndex(3L);
        stored.setBlokNumarasi(122L);
        stored.setBlockHash("0xold");
        stored.setIslendi(false);
        stored.setCanonical(false);
        when(eventRepository
                .findByChainIdAndTransactionHashAndLogIndex(
                        CHAIN_ID, "0xtx", 3L))
                .thenReturn(Optional.of(stored));
        when(islemRepository.findByTransactionHash("0xtx"))
                .thenReturn(Optional.empty());
        BlockchainEventTaramaDurumu cursor =
                new BlockchainEventTaramaDurumu();
        cursor.setChainId(CHAIN_ID);
        cursor.setSonTarananBlok(120L);
        when(cursorRepository.findById(CHAIN_ID))
                .thenReturn(Optional.of(cursor));

        service.kaydetVeIlerle(CHAIN_ID, List.of(eventLog()), 123L);

        verify(eventRepository).save(stored);
        assertEquals(123L, stored.getBlokNumarasi());
        assertEquals("0xblock", stored.getBlockHash());
        assertEquals(true, stored.getCanonical());
        assertEquals(123L, cursor.getSonTarananBlok());
    }

    private Log eventLog() {
        Log log = new Log();
        log.setAddress("0xcontract");
        log.setTransactionHash("0xtx");
        log.setBlockHash("0xblock");
        log.setBlockNumber(Numeric.encodeQuantity(
                BigInteger.valueOf(123)));
        log.setLogIndex(Numeric.encodeQuantity(BigInteger.valueOf(3)));
        log.setTopics(List.of(
                EventEncoder.encode(bagisYapildiEvent()),
                topic(BigInteger.valueOf(4)),
                "0x" + "0".repeat(24)
                        + "1111111111111111111111111111111111111111"));
        log.setData("0x" + word(new BigInteger("250000000000000000"))
                + word(BigInteger.valueOf(1700000000L)));
        return log;
    }

    private Event bagisYapildiEvent() {
        return new Event(
                "BagisYapildi",
                Arrays.asList(
                        new TypeReference<Uint256>(true) {},
                        new TypeReference<Address>(true) {},
                        new TypeReference<Uint256>() {},
                        new TypeReference<Uint256>() {}
                ));
    }

    private String topic(BigInteger value) {
        return "0x" + word(value);
    }

    private String word(BigInteger value) {
        return String.format("%064x", value);
    }
}
