package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.dto.response.KampanyaResponse;
import com.proje.blokzincirbagisplatformu.mapper.KampanyaMapper;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.enums.BagisDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KampanyaDurumu;
import com.proje.blokzincirbagisplatformu.repository.BagisRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.service.KampanyaService;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.ArgumentCaptor;

class KampanyaControllerTest {

    private KampanyaService kampanyaService;
    private KampanyaController controller;

    @BeforeEach
    void setUp() {
        kampanyaService = mock(KampanyaService.class);
        controller = new KampanyaController(
                kampanyaService,
                mock(KampanyaMapper.class),
                mock(CuzdanRepository.class));
    }

    @Test
    void swaggerEmptyArraySortIsConvertedToUnsortedPageable() {
        Pageable requested = PageRequest.of(0, 10, Sort.by("[]"));
        when(kampanyaService.durumaGoreGetir(
                eq(KampanyaDurumu.AKTIF), any(Pageable.class)))
                .thenAnswer(invocation -> Page.empty(
                        invocation.getArgument(1)));
        ArgumentCaptor<Pageable> pageable =
                ArgumentCaptor.forClass(Pageable.class);

        controller.tumKampanyalariGetir(requested);

        verify(kampanyaService).durumaGoreGetir(
                eq(KampanyaDurumu.AKTIF), pageable.capture());
        assertEquals(0, pageable.getValue().getPageNumber());
        assertEquals(10, pageable.getValue().getPageSize());
        assertEquals(Sort.unsorted(), pageable.getValue().getSort());
    }

    @Test
    void validRequestedSortIsPreserved() {
        Pageable requested = PageRequest.of(
                2, 5, Sort.by(Sort.Direction.DESC, "baslik"));
        when(kampanyaService.durumaGoreGetir(
                eq(KampanyaDurumu.AKTIF), any(Pageable.class)))
                .thenAnswer(invocation -> Page.empty(
                        invocation.getArgument(1)));

        controller.tumKampanyalariGetir(requested);

        verify(kampanyaService).durumaGoreGetir(
                KampanyaDurumu.AKTIF, requested);
    }

    @Test
    void campaignDetailPopulatesCollectedDonationTotal() {
        KampanyaMapper mapper = mock(KampanyaMapper.class);
        BagisRepository bagisRepository = mock(BagisRepository.class);
        KampanyaController wiredController = new KampanyaController(
                kampanyaService, mapper, mock(CuzdanRepository.class), bagisRepository);

        Kampanya campaign = new Kampanya();
        campaign.setId(77L);
        when(kampanyaService.erisilebilirKampanyaGetir(77L, "0xuser"))
                .thenReturn(Optional.of(campaign));
        when(mapper.entityToResponse(campaign)).thenReturn(new KampanyaResponse(
                77L, "Test", "Desc", new BigDecimal("10"), "ETH",
                KampanyaDurumu.AKTIF, 1L, "Kurum", null, null, null, null));
        when(bagisRepository.kampanyaBagisTutariGetir(77L, BagisDurumu.BASARILI))
                .thenReturn(new BigDecimal("2.5"));

        var response = wiredController.idIleGetir(77L, "0xuser");

        assertEquals(200, response.getStatusCode().value());
        assertEquals(new BigDecimal("2.5"), response.getBody().toplamBagisTutari());
    }
}
