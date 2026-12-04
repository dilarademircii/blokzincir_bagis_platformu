package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.model.BlockchainEvent;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BlockchainEventConsumerTest {

    @Test
    void continuesAcrossBatchesWhenEarlierEventsRemainPending() {
        BlockchainEventRepository repository =
                mock(BlockchainEventRepository.class);
        BlockchainEventProcessingService processor =
                mock(BlockchainEventProcessingService.class);
        HarcamaBlockchainEventProcessingService expenseProcessor =
                mock(HarcamaBlockchainEventProcessingService.class);
        BlockchainEventConsumer consumer =
                new BlockchainEventConsumer(
                        repository, processor, expenseProcessor);
        Slice<BlockchainEvent> firstBatch = batch(1L, 100L, true);
        Slice<BlockchainEvent> secondBatch = batch(101L, 200L, true);
        Slice<BlockchainEvent> finalBatch = new SliceImpl<>(
                List.<BlockchainEvent>of(), PageRequest.of(0, 100), false);
        when(repository.findByIslendiFalseAndIdGreaterThan(
                org.mockito.ArgumentMatchers.eq(-1L), any()))
                .thenReturn(firstBatch);
        when(repository.findByIslendiFalseAndIdGreaterThan(
                org.mockito.ArgumentMatchers.eq(100L), any()))
                .thenReturn(secondBatch);
        when(repository.findByIslendiFalseAndIdGreaterThan(
                org.mockito.ArgumentMatchers.eq(200L), any()))
                .thenReturn(finalBatch);
        when(processor.process(any())).thenReturn(false);

        consumer.processPendingEvents();

        verify(repository).findByIslendiFalseAndIdGreaterThan(
                org.mockito.ArgumentMatchers.eq(-1L), any());
        verify(repository).findByIslendiFalseAndIdGreaterThan(
                org.mockito.ArgumentMatchers.eq(100L), any());
        verify(repository).findByIslendiFalseAndIdGreaterThan(
                org.mockito.ArgumentMatchers.eq(200L), any());
    }

    private Slice<BlockchainEvent> batch(
            long firstId, long lastId, boolean hasNext) {
        List<BlockchainEvent> events = java.util.stream.LongStream
                .rangeClosed(firstId, lastId)
                .mapToObj(id -> {
                    BlockchainEvent event = new BlockchainEvent();
                    event.setId(id);
                    return event;
                })
                .toList();
        return new SliceImpl<>(events, PageRequest.of(0, 100), hasNext);
    }
}
