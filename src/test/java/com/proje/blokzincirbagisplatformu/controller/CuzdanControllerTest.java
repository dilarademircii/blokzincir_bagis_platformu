
package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.mapper.CuzdanMapper;
import com.proje.blokzincirbagisplatformu.service.CuzdanService;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CuzdanControllerTest {

    private static final String OWNER_WALLET =
            "0x1111111111111111111111111111111111111111";

    private final CuzdanService cuzdanService =
            mock(CuzdanService.class);

    private final CuzdanController controller =
            new CuzdanController(
                    cuzdanService,
                    mock(CuzdanMapper.class)
            );

    @Test
    void nonceCanBeRequestedWithoutAuthentication() {

        when(cuzdanService.nonceOlustur(OWNER_WALLET))
                .thenReturn("challenge");

        var response = controller.nonceOlustur(
                new CuzdanController.NonceRequest(OWNER_WALLET)
        );

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("challenge", response.getBody().nonce());

        verify(cuzdanService).nonceOlustur(OWNER_WALLET);
    }

    @Test
    void signatureCanBeVerifiedWithoutAuthentication() {

        when(cuzdanService.imzaDogrulaVeTokenUret(
                OWNER_WALLET,
                "challenge",
                "signature"
        )).thenReturn("jwt-token");

        var response = controller.imzaDogrula(
                new CuzdanController.ImzaDogrulaRequest(
                        OWNER_WALLET,
                        "challenge",
                        "signature"
                )
        );

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("jwt-token", response.getBody().token());

        verify(cuzdanService).imzaDogrulaVeTokenUret(
                OWNER_WALLET,
                "challenge",
                "signature"
        );
    }
    @Test
    void nonceRequestWithEmptyWalletAddressShouldFailValidation() {

        jakarta.validation.Validator validator =
                jakarta.validation.Validation
                        .buildDefaultValidatorFactory()
                        .getValidator();

        var request = new CuzdanController.NonceRequest("");

        var violations = validator.validate(request);

        assertFalse(violations.isEmpty());
        assertEquals(
                "Cüzdan adresi boş bırakılamaz.",
                violations.iterator().next().getMessage()
        );

        verifyNoInteractions(cuzdanService);
    }}