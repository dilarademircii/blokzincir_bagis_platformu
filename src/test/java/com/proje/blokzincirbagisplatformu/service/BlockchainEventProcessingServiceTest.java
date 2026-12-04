package com.proje.blokzincirbagisplatformu.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proje.blokzincirbagisplatformu.model.Bagis;
import com.proje.blokzincirbagisplatformu.model.BlockchainEvent;
import com.proje.blokzincirbagisplatformu.model.BlockchainIslem;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.enums.BagisDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemTuru;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.Request;
import org.web3j.protocol.core.methods.response.EthBlockNumber;
import org.web3j.protocol.core.methods.response.EthChainId;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BlockchainEventProcessingServiceTest {

    private static final String CONTRACT =
            "0xcccccccccccccccccccccccccccccccccccccccc";
    private static final String DONOR =
            "0xdddddddddddddddddddddddddddddddddddddddd";
    private static final String TX_HASH = "0x" + "a".repeat(64);

    private BlockchainEventRepository eventRepository;
    private BlockchainIslemRepository islemRepository;
    private BlockchainEventProcessingService service;
    private Web3j web3j;

    @BeforeEach
    void setUp() {
        eventRepository = mock(BlockchainEventRepository.class);
        islemRepository = mock(BlockchainIslemRepository.class);
        web3j = mock(Web3j.class);
        service = new BlockchainEventProcessingService(
                eventRepository,
                islemRepository,
                new ObjectMapper(),
                CONTRACT,
                web3j,
                12
        );
        stubChainHead(332L);
    }

    @Test
    void validatedEventIsAppliedOnceAfterRequiredConfirmations() {
        BlockchainEvent event = validEvent();
        BlockchainIslem operation = validOperation();
        when(eventRepository.islenmemisEventiKilitle(1L))
                .thenReturn(Optional.of(event), Optional.empty());
        when(islemRepository.findByTransactionHash(TX_HASH))
                .thenReturn(Optional.of(operation));

        assertTrue(service.process(1L));
        assertFalse(service.process(1L));

        assertEquals(operation, event.getBlockchainIslem());
        assertEquals(321L, operation.getBlokNumarasi());
        assertEquals(event.getBlockHash(), operation.getBlokHash());
        assertTrue(event.getIslendi());
        verify(islemRepository, org.mockito.Mockito.times(1)).save(operation);
        verify(eventRepository, org.mockito.Mockito.times(1)).save(event);
    }

    @Test
    void eventWithoutRequiredConfirmationsRemainsPending() {
        BlockchainEvent event = validEvent();
        when(eventRepository.islenmemisEventiKilitle(1L))
                .thenReturn(Optional.of(event));
        stubChainHead(331L);

        assertFalse(service.process(1L));

        assertFalse(event.getIslendi());
        verify(islemRepository, never()).findByTransactionHash(TX_HASH);
        verify(eventRepository, never()).save(event);
    }

    @Test
    void eventWithoutTransactionRemainsPendingForRetry() {
        BlockchainEvent event = validEvent();
        when(eventRepository.islenmemisEventiKilitle(1L))
                .thenReturn(Optional.of(event));
        when(islemRepository.findByTransactionHash(TX_HASH))
                .thenReturn(Optional.empty());

        assertFalse(service.process(1L));

        assertFalse(event.getIslendi());
        verify(eventRepository, never()).save(event);
        verify(islemRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void invalidPayloadIsRejectedWithoutMarkingEventProcessed() {
        BlockchainEvent event = validEvent();
        event.setEventVerisi("{invalid");
        when(eventRepository.islenmemisEventiKilitle(1L))
                .thenReturn(Optional.of(event));
        when(islemRepository.findByTransactionHash(TX_HASH))
                .thenReturn(Optional.of(validOperation()));

        assertThrows(IllegalArgumentException.class, () -> service.process(1L));

        assertFalse(event.getIslendi());
        verify(eventRepository, never()).save(event);
    }

    @Test
    void alreadyClaimedOrProcessedEventIsNotAppliedAgain() {
        when(eventRepository.islenmemisEventiKilitle(1L))
                .thenReturn(Optional.empty());

        assertFalse(service.process(1L));

        verify(islemRepository, never())
                .findByTransactionHash(TX_HASH);
        verify(eventRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    private BlockchainEvent validEvent() {
        BlockchainEvent event = new BlockchainEvent();
        event.setId(1L);
        event.setChainId(11155111L);
        event.setTransactionHash(TX_HASH);
        event.setEventAdi("BagisYapildi");
        event.setBlokNumarasi(321L);
        event.setBlockHash("0x" + "b".repeat(64));
        event.setContractAddress(CONTRACT);
        event.setCanonical(true);
        event.setIslendi(false);
        event.setEventVerisi("""
                {"kampanyaId":"12","bagisciAdresi":"%s",
                 "tutarWei":"250000000000000000","zamanDamgasi":"123"}
                """.formatted(DONOR));
        return event;
    }

    private void stubChainHead(long latestBlock) {
        EthChainId chainId = new EthChainId();
        chainId.setResult("0xaa36a7");
        Request<?, EthChainId> chainIdRequest = mock(Request.class);
        org.mockito.Mockito.doReturn(chainIdRequest)
                .when(web3j).ethChainId();
        try {
            when(chainIdRequest.send()).thenReturn(chainId);
        } catch (java.io.IOException exception) {
            Assertions.fail(exception);
        }

        EthBlockNumber blockNumber = new EthBlockNumber();
        blockNumber.setResult("0x" + Long.toHexString(latestBlock));
        Request<?, EthBlockNumber> blockNumberRequest = mock(Request.class);
        org.mockito.Mockito.doReturn(blockNumberRequest)
                .when(web3j).ethBlockNumber();
        try {
            when(blockNumberRequest.send()).thenReturn(blockNumber);
        } catch (java.io.IOException exception) {
            Assertions.fail(exception);
        }
    }

    private BlockchainIslem validOperation() {
        Kampanya campaign = new Kampanya();
        campaign.setId(12L);
        Cuzdan wallet = new Cuzdan();
        wallet.setCuzdanAdresi(DONOR);
        Bagis donation = new Bagis();
        donation.setKampanya(campaign);
        donation.setCuzdan(wallet);
        donation.setDurum(BagisDurumu.BEKLEMEDE);
        donation.setTutar(new BigDecimal("0.25"));

        BlockchainIslem operation = new BlockchainIslem();
        operation.setTransactionHash(TX_HASH);
        operation.setChainId(11155111L);
        operation.setIslemTuru(BlockchainIslemTuru.BAGIS);
        operation.setDurum(BlockchainIslemDurumu.BEKLEMEDE);
        operation.setTutar(new BigDecimal("0.25"));
        operation.setGonderenAdres(DONOR);
        operation.setAliciAdres(CONTRACT);
        operation.setBagis(donation);
        return operation;
    }
}
