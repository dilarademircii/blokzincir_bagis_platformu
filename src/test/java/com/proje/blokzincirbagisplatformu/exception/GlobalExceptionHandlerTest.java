package com.proje.blokzincirbagisplatformu.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void accessDeniedMapsToForbiddenWithoutExposingExceptionMessage() {
        var response = handler.yetkisizErisimHatasi(
                new AccessDeniedException("internal detail"));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(
                "Bu işlemi gerçekleştirmek için yetkiniz bulunmamaktadır.",
                response.getBody().getMesaj()
        );
    }

    @Test
    void missingResourceMapsToNotFound() {
        var response = handler.entityBulunamadi(
                new EntityNotFoundException("Kayıt yok."));

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND.value(), response.getBody().getDurum());
    }

    @Test
    void unexpectedErrorDoesNotExposeExceptionDetails() {
        var response = handler.genelHata(
                new RuntimeException("secret request payload"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals(
                "Beklenmeyen bir hata oluştu. Lütfen tekrar deneyin.",
                response.getBody().getMesaj()
        );
    }
}
