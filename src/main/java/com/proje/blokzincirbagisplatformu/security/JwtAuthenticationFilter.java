
package com.proje.blokzincirbagisplatformu.security;

import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import com.proje.blokzincirbagisplatformu.service.JwtService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final CuzdanRepository cuzdanRepository;
    private final KullaniciRepository kullaniciRepository;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            CuzdanRepository cuzdanRepository
    ) {
        this(jwtService, cuzdanRepository, null);
    }

    @Autowired
    public JwtAuthenticationFilter(
            JwtService jwtService,
            CuzdanRepository cuzdanRepository,
            KullaniciRepository kullaniciRepository
    ) {
        this.jwtService = jwtService;
        this.cuzdanRepository = cuzdanRepository;
        this.kullaniciRepository = kullaniciRepository;
    }

    // Herkese açık kampanya GET isteklerinde JWT aranmaz.
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {

        String method = request.getMethod();
        String path = request.getServletPath();

        return method.equalsIgnoreCase("GET")
                && (path.equals("/api/kampanyalar")
                || path.startsWith("/api/kampanyalar/"));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String authorizationHeader =
                request.getHeader("Authorization");

        // Token yoksa kimlik doğrulaması yapılmadan devam edilir.
        if (authorizationHeader == null
                || !authorizationHeader.startsWith("Bearer ")) {

            filterChain.doFilter(request, response);
            return;
        }

        String token = authorizationHeader.substring(7).trim();

        if (token.isBlank()) {
            SecurityContextHolder.clearContext();
            filterChain.doFilter(request, response);
            return;
        }

        try {

            // JWT geçerlilik kontrolü.
            if (!jwtService.tokenGecerliMi(token)) {
                SecurityContextHolder.clearContext();
                filterChain.doFilter(request, response);
                return;
            }

            // Token içerisinden kimlik bilgisini (cüzdan adresi veya e-posta) al.
            String subject =
                    jwtService.tokenIleCuzdanAdresiGetir(token);

            if (subject == null || subject.isBlank()) {
                SecurityContextHolder.clearContext();
                filterChain.doFilter(request, response);
                return;
            }

            Kullanici kullanici = null;
            String principal = subject;

            // Önce cüzdan adresi olarak kontrol et.
            Cuzdan cuzdan = cuzdanRepository
                    .findByCuzdanAdresiIgnoreCase(subject)
                    .orElse(null);

            if (cuzdan != null) {
                if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI) {
                    SecurityContextHolder.clearContext();
                    filterChain.doFilter(request, response);
                    return;
                }
                kullanici = cuzdan.getKullanici();
            } else if (kullaniciRepository != null) {
                // E-posta tabanlı JWT ise kullanıcıyı e-posta ile bul.
                kullanici = kullaniciRepository
                        .findByEmailIgnoreCase(subject)
                        .orElse(null);

                if (kullanici != null) {
                    List<Cuzdan> dogrulanmis = cuzdanRepository
                            .findByKullanici_IdAndDurum(kullanici.getId(), CuzdanDurumu.DOGRULANDI);
                    if (!dogrulanmis.isEmpty()) {
                        principal = dogrulanmis.get(0).getCuzdanAdresi();
                    }
                }
            }

            // Kullanıcı hesap durumu ve rol kontrolü.
            if (kullanici == null
                    || kullanici.getHesapDurumu() != HesapDurumu.AKTIF
                    || kullanici.getRol() == null) {

                SecurityContextHolder.clearContext();
                filterChain.doFilter(request, response);
                return;
            }

            // Kullanıcı rolünü Spring Security yetkisine dönüştür.
            KullaniciRol rol = kullanici.getRol();

            var authorities = List.of(
                    new SimpleGrantedAuthority("ROLE_" + rol.name())
            );

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            principal,
                            null,
                            authorities
                    );

            authentication.setDetails(
                    new WebAuthenticationDetailsSource()
                            .buildDetails(request)
            );

            SecurityContextHolder.getContext()
                    .setAuthentication(authentication);

        } catch (RuntimeException e) {

            // Geçersiz token ile kimlik oluşturulmaz.
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }
}
