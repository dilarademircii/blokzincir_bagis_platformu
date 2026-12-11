package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.model.BlockchainEvent;
import com.proje.blokzincirbagisplatformu.model.BlockchainEventTaramaDurumu;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventTaramaDurumuRepository;
import org.junit.jupiter.api.Test;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameter;
import org.web3j.protocol.core.Request;
import org.web3j.protocol.core.methods.request.EthFilter;
import org.web3j.protocol.core.methods.response.EthBlock;
import org.web3j.protocol.core.methods.response.EthBlockNumber;
import org.web3j.protocol.core.methods.response.EthChainId;
import org.web3j.protocol.core.methods.response.EthLog;

import java.io.IOException;
import java.math.BigInteger;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Web3jEventListenerServiceTest {

    private static final long SEPOLIA_CHAIN_ID = 11155111L;
    private static final String CONTRACT =
            "0xabcdefabcdefabcdefabcdefabcdefabcdefabcd";

    @Test
    void reorgCheckIncludesPreviouslyProcessedEvents() throws IOException {
        Web3j web3j = mock(Web3j.class);
        BlockchainEventIngestionService ingestionService =
                mock(BlockchainEventIngestionService.class);
        BlockchainEventRepository eventRepository =
                mock(BlockchainEventRepository.class);
        BlockchainEventTaramaDurumuRepository cursorRepository =
                mock(BlockchainEventTaramaDurumuRepository.class);

        BlockchainEvent processedEvent = new BlockchainEvent();
        processedEvent.setId(5L);
        processedEvent.setChainId(SEPOLIA_CHAIN_ID);
        processedEvent.setBlokNumarasi(95L);
        processedEvent.setBlockHash("0x" + "b".repeat(64));
        processedEvent.setIslendi(true);
        processedEvent.setCanonical(true);

        when(eventRepository.findByChainIdAndBlokNumarasiGreaterThanEqual(
                SEPOLIA_CHAIN_ID, 87L))
                .thenReturn(List.of(processedEvent));
        BlockchainEventTaramaDurumu cursor =
                new BlockchainEventTaramaDurumu();
        cursor.setChainId(SEPOLIA_CHAIN_ID);
        cursor.setSonTarananBlok(100L);
        when(cursorRepository.findById(SEPOLIA_CHAIN_ID))
                .thenReturn(Optional.of(cursor));

        EthBlockNumber latestBlock = new EthBlockNumber();
        latestBlock.setResult("0x64");
        Request<?, EthBlockNumber> latestBlockRequest = mock(Request.class);
        doReturn(latestBlockRequest).when(web3j).ethBlockNumber();
        when(latestBlockRequest.send()).thenReturn(latestBlock);

        EthChainId chainId = new EthChainId();
        chainId.setResult("0xaa36a7");
        Request<?, EthChainId> chainIdRequest = mock(Request.class);
        doReturn(chainIdRequest).when(web3j).ethChainId();
        when(chainIdRequest.send()).thenReturn(chainId);

        EthBlock.Block canonicalBlock = new EthBlock.Block();
        canonicalBlock.setHash("0x" + "c".repeat(64));
        EthBlock canonicalBlockResponse = new EthBlock();
        canonicalBlockResponse.setResult(canonicalBlock);
        Request<?, EthBlock> canonicalBlockRequest = mock(Request.class);
        doReturn(canonicalBlockRequest).when(web3j).ethGetBlockByNumber(
                any(DefaultBlockParameter.class), eq(false));
        when(canonicalBlockRequest.send()).thenReturn(canonicalBlockResponse);

        EthLog emptyLogs = new EthLog();
        emptyLogs.setResult(List.of());
        Request<?, EthLog> logsRequest = mock(Request.class);
        doReturn(logsRequest).when(web3j).ethGetLogs(any(EthFilter.class));
        when(logsRequest.send()).thenReturn(emptyLogs);

        Web3jEventListenerService listener =
                new Web3jEventListenerService(
                        web3j,
                        ingestionService,
                        eventRepository,
                        cursorRepository,
                        CONTRACT,
                        0,
                        1000,
                        12);

        listener.blockchainEventleriniTara();

        verify(eventRepository)
                .findByChainIdAndBlokNumarasiGreaterThanEqual(
                        SEPOLIA_CHAIN_ID, 87L);
        verify(ingestionService).canonicalDurumunuUzlastir(
                SEPOLIA_CHAIN_ID, 95L, canonicalBlock.getHash());
        verify(ingestionService).kaydetVeIlerle(
                eq(SEPOLIA_CHAIN_ID), eq(List.of()), eq(100L));
    }

    @Test
    void skipsRedundantRpcCallsWhenBlockHasNotAdvanced() throws IOException {
        Web3j web3j = mock(Web3j.class);
        BlockchainEventIngestionService ingestionService =
                mock(BlockchainEventIngestionService.class);
        BlockchainEventRepository eventRepository =
                mock(BlockchainEventRepository.class);
        BlockchainEventTaramaDurumuRepository cursorRepository =
                mock(BlockchainEventTaramaDurumuRepository.class);

        BlockchainEventTaramaDurumu cursor =
                new BlockchainEventTaramaDurumu();
        cursor.setChainId(SEPOLIA_CHAIN_ID);
        cursor.setSonTarananBlok(100L);
        when(cursorRepository.findById(SEPOLIA_CHAIN_ID))
                .thenReturn(Optional.of(cursor));
        when(eventRepository.findByChainIdAndBlokNumarasiGreaterThanEqual(
                SEPOLIA_CHAIN_ID, 87L))
                .thenReturn(List.of());

        EthChainId chainId = new EthChainId();
        chainId.setResult("0xaa36a7");
        Request<?, EthChainId> chainIdRequest = mock(Request.class);
        doReturn(chainIdRequest).when(web3j).ethChainId();
        when(chainIdRequest.send()).thenReturn(chainId);

        EthBlockNumber latestBlock = new EthBlockNumber();
        latestBlock.setResult("0x64");
        Request<?, EthBlockNumber> latestBlockRequest = mock(Request.class);
        doReturn(latestBlockRequest).when(web3j).ethBlockNumber();
        when(latestBlockRequest.send()).thenReturn(latestBlock);

        EthLog emptyLogs = new EthLog();
        emptyLogs.setResult(List.of());
        Request<?, EthLog> logsRequest = mock(Request.class);
        doReturn(logsRequest).when(web3j).ethGetLogs(any(EthFilter.class));
        when(logsRequest.send()).thenReturn(emptyLogs);

        Web3jEventListenerService listener =
                new Web3jEventListenerService(
                        web3j,
                        ingestionService,
                        eventRepository,
                        cursorRepository,
                        CONTRACT,
                        0,
                        1000,
                        12);

        listener.blockchainEventleriniTara();
        listener.blockchainEventleriniTara();

        verify(web3j, times(1)).ethChainId();
        verify(web3j, times(1)).ethGetLogs(any(EthFilter.class));
        verify(ingestionService, times(1)).kaydetVeIlerle(
                eq(SEPOLIA_CHAIN_ID), eq(List.of()), eq(100L));
    }

    @Test
    void appliesBackoffAndDoesNotAdvanceCursorOn429RateLimit() throws IOException {
        Web3j web3j = mock(Web3j.class);
        BlockchainEventIngestionService ingestionService =
                mock(BlockchainEventIngestionService.class);
        BlockchainEventRepository eventRepository =
                mock(BlockchainEventRepository.class);
        BlockchainEventTaramaDurumuRepository cursorRepository =
                mock(BlockchainEventTaramaDurumuRepository.class);

        Request<?, EthChainId> chainIdRequest = mock(Request.class);
        doReturn(chainIdRequest).when(web3j).ethChainId();
        when(chainIdRequest.send()).thenThrow(
                new RuntimeException("Invalid response received: 429; Too Many Requests"));

        Web3jEventListenerService listener =
                new Web3jEventListenerService(
                        web3j,
                        ingestionService,
                        eventRepository,
                        cursorRepository,
                        CONTRACT,
                        0,
                        1000,
                        12);

        listener.blockchainEventleriniTara();
        listener.blockchainEventleriniTara();

        verify(web3j, times(1)).ethChainId();
        verify(web3j, never()).ethBlockNumber();
        verify(ingestionService, never()).kaydetVeIlerle(any(), any(), any(Long.class));
    }
}
