package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.mapper.CuzdanMapper;
import com.proje.blokzincirbagisplatformu.service.CuzdanService;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CuzdanControllerTest {

    private static final String OWNER_WALLET =
            "0x1111111111111111111111111111111111111111";
    private final CuzdanService cuzdanService = mock(CuzdanService.class);
    private final CuzdanController controller = new CuzdanController(
            cuzdanService,
            mock(CuzdanMapper.class)
    );

    @Test
    void nonceCannotBeRequestedForAnotherUsersWallet() {
        assertThrows(
                AccessDeniedException.class,
                () -> controller.nonceOlustur(
                        new CuzdanController.NonceRequest(
                                "0x2222222222222222222222222222222222222222"),
                        OWNER_WALLET
                )
        );

        verifyNoInteractions(cuzdanService);
    }

    @Test
    void ownWalletCanRequestNonce() {
        when(cuzdanService.nonceOlustur(OWNER_WALLET))
                .thenReturn("challenge");

        var response = controller.nonceOlustur(
                new CuzdanController.NonceRequest(OWNER_WALLET),
                OWNER_WALLET.toUpperCase()
        );

        assertEquals(200, response.getStatusCode().value());
        assertEquals("challenge", response.getBody().nonce());
    }

    @Test
    void signatureEndpointCannotTargetAnotherUsersWallet() {
        assertThrows(
                AccessDeniedException.class,
                () -> controller.imzaDogrula(
                        new CuzdanController.ImzaDogrulaRequest(
                                "0x2222222222222222222222222222222222222222",
                                "challenge",
                                "signature"),
                        OWNER_WALLET
                )
        );

        verifyNoInteractions(cuzdanService);
    }
}
