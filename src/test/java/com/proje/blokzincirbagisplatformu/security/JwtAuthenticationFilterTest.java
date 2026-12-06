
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private CuzdanRepository cuzdanRepository;

    @Mock
    private FilterChain filterChain;

    private JwtAuthenticationFilter filter;

    private final String testWallet =
            "0x71C84057889163b53cb1c1d8557b774618e88888";

    private final String testToken = "valid.jwt.token";

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(jwtService, cuzdanRepository);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Geçerli token ile kullanıcı rolü SecurityContext'e aktarılmalıdır")
    void doFilterInternal_ValidToken_ShouldSetAuthentication()
            throws ServletException, IOException {

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + testToken);

        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.tokenGecerliMi(testToken)).thenReturn(true);
        when(jwtService.tokenIleCuzdanAdresiGetir(testToken))
                .thenReturn(testWallet);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(testWallet))
                .thenReturn(Optional.of(wallet(
                        CuzdanDurumu.DOGRULANDI,
                        HesapDurumu.AKTIF,
                        KullaniciRol.SISTEM_YONETICISI
                )));

        filter.doFilterInternal(request, response, filterChain);

        Authentication auth =
                SecurityContextHolder.getContext().getAuthentication();

        assertNotNull(auth);
        assertEquals(testWallet, auth.getPrincipal());

        assertTrue(auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority()
                        .equals("ROLE_SISTEM_YONETICISI")));

        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Authorization header yoksa kullanıcı doğrulanmamalıdır")
    void doFilterInternal_NoHeader_ShouldNotAuthenticate()
            throws ServletException, IOException {

        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilterInternal(request, response, filterChain);

        assertNull(
                SecurityContextHolder.getContext().getAuthentication()
        );

        verify(filterChain).doFilter(request, response);
        verifyNoInteractions(jwtService);
    }

    @Test
    @DisplayName("Geçersiz token ile kullanıcı doğrulanmamalıdır")
    void doFilterInternal_InvalidToken_ShouldNotAuthenticate()
            throws ServletException, IOException {

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + testToken);

        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.tokenGecerliMi(testToken)).thenReturn(false);

        filter.doFilterInternal(request, response, filterChain);

        assertNull(
                SecurityContextHolder.getContext().getAuthentication()
        );

        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Rol bilgisi olmayan token kabul edilmemelidir")
    void doFilterInternal_NullRole_ShouldNotAuthenticate()
            throws ServletException, IOException {

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + testToken);

        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.tokenGecerliMi(testToken)).thenReturn(true);
        when(jwtService.tokenIleCuzdanAdresiGetir(testToken))
                .thenReturn(testWallet);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(testWallet))
                .thenReturn(Optional.of(wallet(
                        CuzdanDurumu.DOGRULANDI,
                        HesapDurumu.AKTIF,
                        null
                )));

        filter.doFilterInternal(request, response, filterChain);

        assertNull(
                SecurityContextHolder.getContext().getAuthentication()
        );

        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Boş cüzdan adresi bulunan token kabul edilmemelidir")
    void doFilterInternal_BlankWallet_ShouldNotAuthenticate()
            throws ServletException, IOException {

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + testToken);

        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.tokenGecerliMi(testToken)).thenReturn(true);
        when(jwtService.tokenIleCuzdanAdresiGetir(testToken))
                .thenReturn(" ");

        filter.doFilterInternal(request, response, filterChain);

        assertNull(
                SecurityContextHolder.getContext().getAuthentication()
        );

        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Pasif hesabın geçerli token'ı kabul edilmemelidir")
    void doFilterInternal_InactiveAccount_ShouldNotAuthenticate()
            throws ServletException, IOException {

        MockHttpServletRequest request = authorizedRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtService.tokenGecerliMi(testToken)).thenReturn(true);
        when(jwtService.tokenIleCuzdanAdresiGetir(testToken))
                .thenReturn(testWallet);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(testWallet))
                .thenReturn(Optional.of(wallet(
                        CuzdanDurumu.DOGRULANDI,
                        HesapDurumu.PASIF,
                        KullaniciRol.BAGISCI
                )));

        filter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("İptal edilmiş cüzdanın geçerli token'ı kabul edilmemelidir")
    void doFilterInternal_CancelledWallet_ShouldNotAuthenticate()
            throws ServletException, IOException {

        MockHttpServletRequest request = authorizedRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtService.tokenGecerliMi(testToken)).thenReturn(true);
        when(jwtService.tokenIleCuzdanAdresiGetir(testToken))
                .thenReturn(testWallet);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(testWallet))
                .thenReturn(Optional.of(wallet(
                        CuzdanDurumu.IPTAL,
                        HesapDurumu.AKTIF,
                        KullaniciRol.BAGISCI
                )));

        filter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Eski JWT rolü yerine veritabanındaki güncel rol kullanılmalıdır")
    void doFilterInternal_ChangedRole_ShouldUseCurrentDatabaseRole()
            throws ServletException, IOException {

        MockHttpServletRequest request = authorizedRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtService.tokenGecerliMi(testToken)).thenReturn(true);
        when(jwtService.tokenIleCuzdanAdresiGetir(testToken))
                .thenReturn(testWallet);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(testWallet))
                .thenReturn(Optional.of(wallet(
                        CuzdanDurumu.DOGRULANDI,
                        HesapDurumu.AKTIF,
                        KullaniciRol.BAGISCI
                )));

        filter.doFilterInternal(request, response, filterChain);

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(authentication);
        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_BAGISCI")));
        assertFalse(authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        authority.getAuthority()
                                .equals("ROLE_SISTEM_YONETICISI")));
    }

    @Test
    @DisplayName("Sistemde bulunmayan cüzdanın token'ı kabul edilmemelidir")
    void doFilterInternal_UnknownWallet_ShouldNotAuthenticate()
            throws ServletException, IOException {

        MockHttpServletRequest request = authorizedRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtService.tokenGecerliMi(testToken)).thenReturn(true);
        when(jwtService.tokenIleCuzdanAdresiGetir(testToken))
                .thenReturn(testWallet);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(testWallet))
                .thenReturn(Optional.empty());

        filter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    private MockHttpServletRequest authorizedRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + testToken);
        return request;
    }

    private Cuzdan wallet(
            CuzdanDurumu walletStatus,
            HesapDurumu accountStatus,
            KullaniciRol role
    ) {
        Kullanici user = new Kullanici();
        user.setHesapDurumu(accountStatus);
        user.setRol(role);

        Cuzdan wallet = new Cuzdan();
        wallet.setCuzdanAdresi(testWallet);
        wallet.setDurum(walletStatus);
        wallet.setKullanici(user);
        return wallet;
    }

    @Test
    @DisplayName("Boş Bearer token kabul edilmemelidir")
    void doFilterInternal_BlankToken_ShouldNotAuthenticate()
            throws ServletException, IOException {

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer ");

        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilterInternal(request, response, filterChain);

        assertNull(
                SecurityContextHolder.getContext().getAuthentication()
        );

        verify(filterChain).doFilter(request, response);
        verifyNoInteractions(jwtService);
    }

    @Test
    @DisplayName("Legacy wallet nonce route should still authenticate valid JWT")
    void doFilter_LegacyWalletNonceRoute_ShouldAuthenticateValidJwt()
            throws ServletException, IOException {

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/cuzdanlar/nonce");
        request.setServletPath("/api/cuzdanlar/nonce");
        request.addHeader("Authorization", "Bearer " + testToken);
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.tokenGecerliMi(testToken)).thenReturn(true);
        when(jwtService.tokenIleCuzdanAdresiGetir(testToken))
                .thenReturn(testWallet);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(testWallet))
                .thenReturn(Optional.of(wallet(
                        CuzdanDurumu.DOGRULANDI,
                        HesapDurumu.AKTIF,
                        KullaniciRol.BAGISCI
                )));

        filter.doFilter(request, response, filterChain);

        Authentication auth =
                SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals(testWallet, auth.getPrincipal());
        verify(filterChain).doFilter(request, response);
    }
}
