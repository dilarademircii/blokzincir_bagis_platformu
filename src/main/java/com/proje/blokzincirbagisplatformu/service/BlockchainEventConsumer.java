package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.model.BlockchainEvent;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class BlockchainEventConsumer {

    private static final Logger logger =
            LoggerFactory.getLogger(BlockchainEventConsumer.class);
    private static final int BATCH_SIZE = 100;

    private final BlockchainEventRepository eventRepository;
    private final BlockchainEventProcessingService processingService;
    private final HarcamaBlockchainEventProcessingService
            harcamaProcessingService;

    public BlockchainEventConsumer(
            BlockchainEventRepository eventRepository,
            BlockchainEventProcessingService processingService,
            HarcamaBlockchainEventProcessingService
                    harcamaProcessingService) {
        this.eventRepository = eventRepository;
        this.processingService = processingService;
        this.harcamaProcessingService = harcamaProcessingService;
    }

    @Scheduled(
            fixedDelayString =
                    "${blockchain.event-processing-interval-ms:30000}")
    public void processPendingEvents() {
        long lastSeenId = -1L;
        Slice<BlockchainEvent> events;
        do {
            Pageable pageable = PageRequest.of(
                    0, BATCH_SIZE, Sort.by(Sort.Direction.ASC, "id"));
            events = eventRepository
                    .findByIslendiFalseAndIdGreaterThan(lastSeenId, pageable);
            for (BlockchainEvent event : events.getContent()) {
                lastSeenId = event.getId();
                try {
                    boolean processed = "ExpenseRecorded".equals(
                            event.getEventAdi())
                            ? harcamaProcessingService.process(event.getId())
                            : processingService.process(event.getId());
                    if (!processed) {
                        logger.debug(
                                "Blockchain event {} remains pending for its matching canonical operation.",
                                event.getId());
                    }
                } catch (RuntimeException exception) {
                    logger.warn(
                            "Blockchain event {} could not be processed; it will be retried.",
                            event.getId(),
                            exception);
                }
            }
        } while (events.hasNext());
    }
}
