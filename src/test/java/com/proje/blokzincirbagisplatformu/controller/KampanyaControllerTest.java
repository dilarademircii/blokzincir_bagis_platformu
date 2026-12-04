package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.mapper.KampanyaMapper;
import com.proje.blokzincirbagisplatformu.model.enums.KampanyaDurumu;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.service.KampanyaService;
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
}
