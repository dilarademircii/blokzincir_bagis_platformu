
package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;

    private final String secretKey =
            "bu-test-icin-cok-guvenli-ve-en-az-256-bit-uzunlugunda-bir-anahtar-degeridir";

    private final long expiration = 3600000;

    private final String testWallet =
            "0x71C84057889163b53cb1c1d8557b774618e88888";

    @BeforeEach
    void setUp() {

        jwtService = new JwtService();

        ReflectionTestUtils.setField(
                jwtService,
                "secretKey",
                secretKey
        );

        ReflectionTestUtils.setField(
                jwtService,
                "expiration",
                expiration
        );
    }

    @Test
    @DisplayName("JWT üretildiğinde cüzdan adresi ve rol doğru olmalıdır")
    void generateToken_ShouldContainWalletAddressAndRole() {

        String token = jwtService.generateToken(
                testWallet,
                KullaniciRol.SISTEM_YONETICISI
        );

        assertNotNull(token);
        assertTrue(jwtService.tokenGecerliMi(token));

        assertEquals(
                testWallet,
                jwtService.tokenIleCuzdanAdresiGetir(token)
        );

        assertEquals(
                KullaniciRol.SISTEM_YONETICISI,
                jwtService.tokenIleRolGetir(token)
        );
    }

    @Test
    @DisplayName("Rol belirtilmeden JWT üretilmemelidir")
    void generateToken_NullRole_ShouldThrowException() {

        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.generateToken(testWallet, null)
        );
    }

    @Test
    @DisplayName("Boş cüzdan adresiyle JWT üretilmemelidir")
    void generateToken_BlankWallet_ShouldThrowException() {

        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.generateToken(
                        " ",
                        KullaniciRol.BAGISCI
                )
        );
    }

    @Test
    @DisplayName("Rol claim'i bulunmayan token geçersiz olmalıdır")
    void tokenGecerliMi_TokenWithoutRole_ShouldReturnFalse() {

        Date now = new Date();

        String token = Jwts.builder()
                .subject(testWallet)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expiration))
                .signWith(
                        Keys.hmacShaKeyFor(
                                secretKey.getBytes(StandardCharsets.UTF_8)
                        )
                )
                .compact();

        assertFalse(jwtService.tokenGecerliMi(token));
        assertNull(jwtService.tokenIleRolGetir(token));
    }

    @Test
    @DisplayName("Geçersiz token gönderildiğinde false dönmelidir")
    void tokenGecerliMi_InvalidToken_ShouldReturnFalse() {

        assertFalse(
                jwtService.tokenGecerliMi("gecersiz.token.degeri")
        );
    }

    @Test
    @DisplayName("Boş token geçersiz olmalıdır")
    void tokenGecerliMi_EmptyToken_ShouldReturnFalse() {

        assertFalse(jwtService.tokenGecerliMi(""));
    }

    @Test
    @DisplayName("Süresi dolmuş JWT geçersiz olmalıdır")
    void tokenGecerliMi_ExpiredToken_ShouldReturnFalse() {
        Date now = new Date();
        String expiredToken = Jwts.builder()
                .subject(testWallet)
                .claim(JwtService.ROL_CLAIM, KullaniciRol.BAGISCI.name())
                .issuedAt(new Date(now.getTime() - 10_000))
                .expiration(new Date(now.getTime() - 1_000))
                .signWith(Keys.hmacShaKeyFor(
                        secretKey.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertFalse(jwtService.tokenGecerliMi(expiredToken));
        assertNull(jwtService.tokenIleRolGetir(expiredToken));
    }

    @Test
    @DisplayName("İmza içeriği değiştirilmiş JWT geçersiz olmalıdır")
    void tokenGecerliMi_TamperedToken_ShouldReturnFalse() {
        String token = jwtService.generateToken(testWallet, KullaniciRol.BAGISCI);
        String tamperedToken = token.substring(0, token.length() - 2)
                + (token.endsWith("a") ? "b" : "a");

        assertFalse(jwtService.tokenGecerliMi(tamperedToken));
    }

    @Test
    @DisplayName("Farklı secret ile imzalanmış JWT geçersiz olmalıdır")
    void tokenGecerliMi_WrongSecret_ShouldReturnFalse() {
        String token = jwtService.generateToken(testWallet, KullaniciRol.BAGISCI);
        JwtService otherService = new JwtService();
        ReflectionTestUtils.setField(
                otherService,
                "secretKey",
                "another-test-secret-that-is-also-long-enough-for-hmac-256");
        ReflectionTestUtils.setField(otherService, "expiration", expiration);

        assertFalse(otherService.tokenGecerliMi(token));
    }
}
