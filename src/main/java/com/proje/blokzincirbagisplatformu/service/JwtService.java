
package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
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

    // Cüzdan adresi ve gerçek kullanıcı rolünü içeren JWT üretir.
    public String generateToken(String walletAddress, KullaniciRol rol) {

        Date simdikiZaman = new Date();
        Date bitisZamani = new Date(
                simdikiZaman.getTime() + expiration
        );

        SecretKey key = anahtarOlustur();

        var builder = Jwts.builder()
                .subject(walletAddress)
                .issuedAt(simdikiZaman)
                .expiration(bitisZamani)
                .signWith(key);

        if (rol != null) {
            builder.claim(ROL_CLAIM, rol.name());
        }

        return builder.compact();
    }

    // Geriye dönük uyumluluk: rol belirtilmezse varsayılan çağrı.
    public String generateToken(String walletAddress) {
        return generateToken(walletAddress, KullaniciRol.BAGISCI);
    }

    public String tokenIleCuzdanAdresiGetir(String token) {
        return claimsGetir(token).getSubject();
    }

    // Token içerisindeki rol claim'ini okur.
    public KullaniciRol tokenIleRolGetir(String token) {
        try {
            String rolAdi = claimsGetir(token).get(ROL_CLAIM, String.class);
            if (rolAdi != null && !rolAdi.isBlank()) {
                return KullaniciRol.valueOf(rolAdi);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public boolean tokenGecerliMi(String token) {
        try {
            tokenIleCuzdanAdresiGetir(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private Claims claimsGetir(String token) {
        return Jwts.parser()
                .verifyWith(anahtarOlustur())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private SecretKey anahtarOlustur() {
        return Keys.hmacShaKeyFor(
                secretKey.getBytes(StandardCharsets.UTF_8)
        );
    }
}
