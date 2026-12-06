
package com.proje.blokzincirbagisplatformu.security;

import com.proje.blokzincirbagisplatformu.controller.CuzdanController;
import com.proje.blokzincirbagisplatformu.service.CuzdanService;
import com.proje.blokzincirbagisplatformu.mapper.CuzdanMapper;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RolYetkilendirmeTest {

    public static class TestServisi {

        @PreAuthorize("hasRole('SISTEM_YONETICISI')")
        public void yoneticiIslemi() {
        }
    }

    @Configuration
    @EnableMethodSecurity
    static class TestConfig {

        @Bean
        TestServisi testServisi() {
            return new TestServisi();
        }
    }

    @Test
    void bagisciYoneticiIsleminiYapamamali() {

        try (var context =
                     new AnnotationConfigApplicationContext(TestConfig.class)) {

            TestServisi servis = context.getBean(TestServisi.class);

            var authentication = new UsernamePasswordAuthenticationToken(
                    "bagisci",
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_BAGISCI"))
            );

            SecurityContextHolder.getContext().setAuthentication(authentication);

            assertThrows(
                    Exception.class,
                    servis::yoneticiIslemi
            );

        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void sistemYoneticisiYoneticiIsleminiYapabilmeli() {

        try (var context =
                     new AnnotationConfigApplicationContext(TestConfig.class)) {

            TestServisi servis = context.getBean(TestServisi.class);

            var authentication = new UsernamePasswordAuthenticationToken(
                    "yonetici",
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_SISTEM_YONETICISI"))
            );

            SecurityContextHolder.getContext().setAuthentication(authentication);

            assertDoesNotThrow(servis::yoneticiIslemi);

        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
