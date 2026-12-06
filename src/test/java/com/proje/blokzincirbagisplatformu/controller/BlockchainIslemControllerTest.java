package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.mapper.BlockchainIslemMapper;
import com.proje.blokzincirbagisplatformu.service.BagisSozlesmesiService;
import com.proje.blokzincirbagisplatformu.service.BlockchainIslemService;
import com.proje.blokzincirbagisplatformu.service.HarcamaBlockchainKontrolService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BlockchainIslemControllerTest {

    @Test
    void rpcDisconnectReturnsServiceUnavailableInsteadOfCrashing() throws Exception {
        BagisSozlesmesiService bagisSozlesmesiService = mock(BagisSozlesmesiService.class);
        HarcamaBlockchainKontrolService harcamaKontrolService = mock(HarcamaBlockchainKontrolService.class);
        BlockchainIslemController controller = new BlockchainIslemController();
        ReflectionTestUtils.setField(controller, "bagisSozlesmesiService", bagisSozlesmesiService);
        ReflectionTestUtils.setField(controller, "harcamaBlockchainKontrolService", harcamaKontrolService);
        ReflectionTestUtils.setField(controller, "blockchainIslemService", mock(BlockchainIslemService.class));
        ReflectionTestUtils.setField(controller, "blockchainIslemMapper", mock(BlockchainIslemMapper.class));

        when(bagisSozlesmesiService.agIdGetir()).thenThrow(new IOException("Connection refused"));
        when(harcamaKontrolService.kontrolEt()).thenThrow(new IOException("Timeout"));

        ResponseStatusException kontrolEx = assertThrows(
                ResponseStatusException.class, controller::blockchainKontrol);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, kontrolEx.getStatusCode());

        ResponseStatusException harcamaEx = assertThrows(
                ResponseStatusException.class, controller::harcamaBlockchainKontrol);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, harcamaEx.getStatusCode());
    }
}
