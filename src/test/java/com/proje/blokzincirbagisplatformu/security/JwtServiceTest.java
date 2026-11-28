package com.proje.blokzincirbagisplatformu.security;

import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;
    private final String secretKey = "bu-test-icin-cok-guvenli-ve-en-az-256-bit-uzunlugunda-bir-anahtar-degeridir";
    private final long expiration = 3600000; // 1 saat
    private final String testWallet = "0x71C84057889163b53cb1c1d8557b774618e88888";

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", secretKey);
        ReflectionTestUtils.setField(jwtService, "expiration", expiration);
    }

    @Test
    @DisplayName("Token üretildiğinde subject cüzdan adresi ve claim rol doğru olmalıdır")
    void generateToken_ShouldContainWalletAddressAndRole() {
        String token = jwtService.generateToken(testWallet, KullaniciRol.SISTEM_YONETICISI);

        assertNotNull(token);
        assertTrue(jwtService.tokenGecerliMi(token));

        String walletAddress = jwtService.tokenIleCuzdanAdresiGetir(token);
        assertEquals(testWallet, walletAddress);

        KullaniciRol rol = jwtService.tokenIleRolGetir(token);
        assertEquals(KullaniciRol.SISTEM_YONETICISI, rol);
    }

    @Test
    @DisplayName("Varsayılan token üretiminde BAGISCI rolü atanmalıdır")
    void generateToken_DefaultRole_ShouldBeBagisci() {
        String token = jwtService.generateToken(testWallet);

        assertNotNull(token);
        assertTrue(jwtService.tokenGecerliMi(token));

        KullaniciRol rol = jwtService.tokenIleRolGetir(token);
        assertEquals(KullaniciRol.BAGISCI, rol);
    }

    @Test
    @DisplayName("Geçersiz token gönderildiğinde tokenGecerliMi false dönmelidir")
    void tokenGecerliMi_InvalidToken_ShouldReturnFalse() {
        assertFalse(jwtService.tokenGecerliMi("gecersiz.token.degeri"));
    }
}
