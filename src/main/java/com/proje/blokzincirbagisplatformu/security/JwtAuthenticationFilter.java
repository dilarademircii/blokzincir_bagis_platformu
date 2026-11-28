
package com.proje.blokzincirbagisplatformu.security;

import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.service.JwtService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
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

    public JwtAuthenticationFilter(
            JwtService jwtService,
            CuzdanRepository cuzdanRepository
    ) {
        this.jwtService = jwtService;
        this.cuzdanRepository = cuzdanRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String authorizationHeader =
                request.getHeader("Authorization");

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
            if (jwtService.tokenGecerliMi(token)) {

                String walletAddress =
                        jwtService.tokenIleCuzdanAdresiGetir(token);

                if (walletAddress == null || walletAddress.isBlank()) {

                    SecurityContextHolder.clearContext();

                } else {
                    Cuzdan cuzdan = cuzdanRepository
                            .findByCuzdanAdresiIgnoreCase(walletAddress)
                            .orElse(null);

                    if (cuzdan == null
                            || cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI) {
                        SecurityContextHolder.clearContext();
                    } else {
                        Kullanici kullanici = cuzdan.getKullanici();

                        if (kullanici == null
                                || kullanici.getHesapDurumu()
                                != HesapDurumu.AKTIF
                                || kullanici.getRol() == null) {
                            SecurityContextHolder.clearContext();
                        } else {
                            KullaniciRol rol = kullanici.getRol();
                            var authorities = List.of(
                                    new SimpleGrantedAuthority(
                                            "ROLE_" + rol.name()
                                    )
                            );

                            UsernamePasswordAuthenticationToken authentication =
                                    new UsernamePasswordAuthenticationToken(
                                            walletAddress,
                                            null,
                                            authorities
                                    );

                            authentication.setDetails(
                                    new WebAuthenticationDetailsSource()
                                            .buildDetails(request)
                            );

                            SecurityContextHolder.getContext()
                                    .setAuthentication(authentication);
                        }
                    }
                }

            } else {
                SecurityContextHolder.clearContext();
            }

        } catch (RuntimeException e) {
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }
}
