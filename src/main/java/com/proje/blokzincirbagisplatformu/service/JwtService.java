
package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {

    public static final String ROL_CLAIM = "rol";

    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${jwt.expiration}")
    private long expiration;

    public String generateToken(String walletAddress, KullaniciRol rol) {

        if (walletAddress == null || walletAddress.isBlank()) {
            throw new IllegalArgumentException("Cüzdan adresi boş olamaz.");
        }

        if (rol == null) {
            throw new IllegalArgumentException("Kullanıcı rolü boş olamaz.");
        }

        if (expiration <= 0) {
            throw new IllegalStateException("JWT geçerlilik süresi pozitif olmalıdır.");
        }

        Date simdikiZaman = new Date();
        Date bitisZamani = new Date(simdikiZaman.getTime() + expiration);

        SecretKey key = anahtarOlustur();

        return Jwts.builder()
                .subject(walletAddress)
                .claim(ROL_CLAIM, rol.name())
                .issuedAt(simdikiZaman)
                .expiration(bitisZamani)
                .signWith(key)
                .compact();
    }

    public String tokenIleCuzdanAdresiGetir(String token) {
        return claimsGetir(token).getSubject();
    }

    public KullaniciRol tokenIleRolGetir(String token) {
        try {
            String rolAdi = claimsGetir(token).get(ROL_CLAIM, String.class);

            if (rolAdi == null || rolAdi.isBlank()) {
                return null;
            }

            return KullaniciRol.valueOf(rolAdi);

        } catch (Exception e) {
            return null;
        }
    }

    public boolean tokenGecerliMi(String token) {
        try {
            Claims claims = claimsGetir(token);

            String walletAddress = claims.getSubject();
            String rolAdi = claims.get(ROL_CLAIM, String.class);

            if (walletAddress == null || walletAddress.isBlank()) {
                return false;
            }

            if (rolAdi == null || rolAdi.isBlank()) {
                return false;
            }

            KullaniciRol.valueOf(rolAdi);

            return true;

        } catch (Exception e) {
            return false;
        }
    }

    private Claims claimsGetir(String token) {

        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("JWT token boş olamaz.");
        }

        return Jwts.parser()
                .verifyWith(anahtarOlustur())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
    @PostConstruct
    public void jwtAyarlariniKontrolEt() {
        anahtarOlustur();

        if (expiration <= 0) {
            throw new IllegalStateException(
                    "JWT geçerlilik süresi pozitif olmalıdır."
            );
        }
    }
    private SecretKey anahtarOlustur() {

        if (secretKey == null || secretKey.isBlank()) {
            throw new IllegalStateException("JWT secret tanımlanmamış.");
        }

        byte[] keyBytes = secretKey.getBytes(StandardCharsets.UTF_8);

        if (keyBytes.length < 32) {
            throw new IllegalStateException(
                    "JWT secret en az 32 byte uzunluğunda olmalıdır."
            );
        }

        return Keys.hmacShaKeyFor(keyBytes);
    }
}
