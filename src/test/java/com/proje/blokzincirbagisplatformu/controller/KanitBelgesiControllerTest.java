package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.dto.response.KanitBelgesiResponse;
import com.proje.blokzincirbagisplatformu.service.HarcamaService;
import com.proje.blokzincirbagisplatformu.service.KanitBelgesiDosyaService;
import com.proje.blokzincirbagisplatformu.service.KanitBelgesiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class KanitBelgesiControllerTest {

    private KanitBelgesiService kanitBelgesiService;
    private HarcamaService harcamaService;
    private KanitBelgesiController controller;

    @BeforeEach
    void setUp() {
        kanitBelgesiService = mock(KanitBelgesiService.class);
        harcamaService = mock(HarcamaService.class);
        controller = new KanitBelgesiController(
                kanitBelgesiService,
                mock(KanitBelgesiDosyaService.class),
                harcamaService);
    }

    @Test
    void unauthorizedEvidenceAndMissingEvidenceBothReturnNotFound() {
        when(kanitBelgesiService.detayliGetir(11L))
                .thenReturn(Optional.of(new KanitBelgesiResponse(
                        11L, "invoice.pdf", "hash", null, 22L,
                        "Expense", 33L, "User", null)));
        when(harcamaService.detayliGetir(22L, "0xwallet"))
                .thenThrow(new AccessDeniedException("Denied"));

        ResponseEntity<KanitBelgesiResponse> denied =
                controller.belgeDetayiniGetir(11L, "0xwallet");

        when(kanitBelgesiService.detayliGetir(12L))
                .thenReturn(Optional.empty());
        ResponseEntity<KanitBelgesiResponse> missing =
                controller.belgeDetayiniGetir(12L, "0xwallet");

        assertEquals(404, denied.getStatusCode().value());
        assertEquals(denied.getStatusCode(), missing.getStatusCode());
        assertEquals(denied.getBody(), missing.getBody());
    }
}
