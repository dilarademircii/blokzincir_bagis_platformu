
package com.proje.blokzincirbagisplatformu.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proje.blokzincirbagisplatformu.exception.HataYaniti;
import com.proje.blokzincirbagisplatformu.security.JwtAuthenticationFilter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ObjectMapper objectMapper;

    @Value("${cors.allowed-origins:}")
    private String allowedOrigins;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            ObjectMapper objectMapper
    ) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.objectMapper = objectMapper;
    }

    @Bean
    @ConditionalOnWebApplication(
            type = ConditionalOnWebApplication.Type.SERVLET
    )
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
                .cors(cors ->
                        cors.configurationSource(corsConfigurationSource())
                )

                // JWT kullanıldığı için CSRF koruması devre dışı.
                .csrf(csrf -> csrf.disable())

                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())

                // Sunucu tarafında oturum tutulmaz.
                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                // Güvenlik hatalarının standart JSON formatında dönmesi.
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, error) ->
                                securityError(
                                        response,
                                        HttpStatus.UNAUTHORIZED,
                                        "KIMLIK_DOGRULANMADI",
                                        "Geçerli bir erişim tokenı gereklidir."
                                )
                        )
                        .accessDeniedHandler((request, response, error) ->
                                securityError(
                                        response,
                                        HttpStatus.FORBIDDEN,
                                        "YETKISIZ_ERISIM",
                                        "Bu işlemi gerçekleştirmek için yetkiniz bulunmamaktadır."
                                )
                        )
                )

                .authorizeHttpRequests(auth -> auth

                        // İlk cüzdan girişi, e-posta kimlik doğrulama ve kayıt işlemleri.
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/wallet/nonce",
                                "/api/auth/wallet/verify",
                                "/api/auth/kayit",
                                "/api/auth/eposta-dogrula",
                                "/api/auth/kod-tekrar-gonder",
                                "/api/auth/giris",
                                "/api/auth/sifremi-unuttum",
                                "/api/auth/sifre-sifirla",
                                "/api/kullanicilar/kayit"
                        ).permitAll()

                        // Kampanyaları ve şeffaflık/teslim özetlerini giriş yapmadan görüntüleme.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/kampanyalar",
                                "/api/kampanyalar/**",
                                "/api/seffaflik/**",
                                "/api/teslimler/kampanya/**"
                        ).permitAll()

                        // Swagger dokümantasyonu.
                        .requestMatchers(
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**"
                        ).permitAll()

                        // Diğer bütün API isteklerinde JWT zorunludur.
                        .anyRequest().authenticated()
                )

                // JWT filtresi kullanıcı adı/şifre filtresinden önce çalışır.
                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }

    // Güvenlik hata yanıtı.
    private void securityError(
            jakarta.servlet.http.HttpServletResponse response,
            HttpStatus status,
            String code,
            String message
    ) throws java.io.IOException {

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Cache-Control", "no-store");

        objectMapper.writeValue(
                response.getOutputStream(),
                new HataYaniti(status.value(), code, message)
        );
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Kullanıcı adı/parola girişi için Spring Security form login devre dışı.
    @Bean
    public UserDetailsService jwtOnlyUserDetailsService() {
        return username -> {
            throw new UsernameNotFoundException(
                    "Kullanıcı adı/parola girişi bu uygulamada etkin değil."
            );
        };
    }

    // CORS ayarları.
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration configuration = new CorsConfiguration();

        List<String> origins = Arrays.stream(
                        allowedOrigins.split(",")
                )
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();

        configuration.setAllowedOrigins(origins);

        configuration.setAllowedMethods(List.of(
                "GET",
                "POST",
                "PUT",
                "PATCH",
                "DELETE",
                "OPTIONS"
        ));

        configuration.setAllowedHeaders(List.of(
                "Authorization",
                "Content-Type",
                "Accept",
                "X-Requested-With"
        ));

        configuration.setExposedHeaders(List.of(
                "Authorization"
        ));

        // Cookie kullanılmıyor, Bearer token kullanılıyor.
        configuration.setAllowCredentials(false);

        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }
}
