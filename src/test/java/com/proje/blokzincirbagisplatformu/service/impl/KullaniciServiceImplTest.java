package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.request.KullaniciKayitRequest;
import com.proje.blokzincirbagisplatformu.mapper.KullaniciMapper;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import com.proje.blokzincirbagisplatformu.service.BildirimService;
import com.proje.blokzincirbagisplatformu.service.DenetimKaydiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class KullaniciServiceImplTest {

    private static final String EMAIL = "donor@example.com";
    private static final String WALLET =
            "0x1111111111111111111111111111111111111111";

    private KullaniciRepository kullaniciRepository;
    private CuzdanRepository cuzdanRepository;
    private KullaniciMapper kullaniciMapper;
    private KullaniciServiceImpl service;

    @BeforeEach
    void setUp() {
        kullaniciRepository = mock(KullaniciRepository.class);
        cuzdanRepository = mock(CuzdanRepository.class);
        kullaniciMapper = mock(KullaniciMapper.class);
        service = new KullaniciServiceImpl(
                kullaniciRepository,
                cuzdanRepository,
                kullaniciMapper,
                mock(BildirimService.class),
                mock(DenetimKaydiService.class)
        );
    }

    @Test
    void kayitOlusturCreatesActiveDonorAndUnverifiedWallet() {
        KullaniciKayitRequest request = request();
        Kullanici user = new Kullanici();
        when(kullaniciMapper.kayitRequestToEntity(request)).thenReturn(user);
        when(kullaniciRepository.save(user)).thenReturn(user);

        assertEquals(user, service.kayitOlustur(request));

        assertEquals("donor@example.com", user.getEmail());
        assertEquals(KullaniciRol.BAGISCI, user.getRol());
        assertEquals(HesapDurumu.AKTIF, user.getHesapDurumu());
        assertNull(user.getKurum());
        assertNull(user.getSifreHash());
        verify(cuzdanRepository).save(argThat(wallet ->
                WALLET.equals(wallet.getCuzdanAdresi())
                        && "Sepolia".equals(wallet.getAgAdi())
                        && wallet.getKullanici() == user
                        && wallet.getDurum() == CuzdanDurumu.DOGRULANMADI
        ));
    }

    @Test
    void kayitOlusturRejectsDuplicateEmail() {
        when(kullaniciRepository.existsByEmailIgnoreCase(EMAIL))
                .thenReturn(true);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.kayitOlustur(request())
        );

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verifyNoInteractions(cuzdanRepository, kullaniciMapper);
    }

    @Test
    void kayitOlusturRejectsDuplicateWallet() {
        when(cuzdanRepository.existsByCuzdanAdresiIgnoreCase(WALLET))
                .thenReturn(true);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.kayitOlustur(request())
        );

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(kullaniciRepository).existsByEmailIgnoreCase(EMAIL);
        verifyNoInteractions(kullaniciMapper);
    }

    private KullaniciKayitRequest request() {
        return new KullaniciKayitRequest(
                "Ada",
                "Yılmaz",
                EMAIL,
                null,
                WALLET,
                "Sepolia"
        );
    }
}
