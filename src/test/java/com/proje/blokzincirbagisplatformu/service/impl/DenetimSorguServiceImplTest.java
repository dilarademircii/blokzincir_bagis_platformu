package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.DenetimKaydiRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class DenetimSorguServiceImplTest {

    private CuzdanRepository cuzdanRepository;
    private DenetimKaydiRepository denetimRepository;
    private DenetimSorguServiceImpl service;

    @BeforeEach
    void setUp() {
        cuzdanRepository = mock(CuzdanRepository.class);
        denetimRepository = mock(DenetimKaydiRepository.class);
        service = new DenetimSorguServiceImpl(
                denetimRepository, cuzdanRepository);
    }

    @Test
    void auditorCanReadFilteredAuditMetadata() {
        Cuzdan wallet = wallet(KullaniciRol.DENETCI);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase("auditor"))
                .thenReturn(Optional.of(wallet));
        when(denetimRepository.filtrele(
                any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of()));

        service.filtrele(
                "auditor", null, null, "CAMPAIGN_APPROVED", 7L,
                "Kampanya", 8L, PageRequest.of(0, 20));

        verify(denetimRepository).filtrele(
                null, null, "CAMPAIGN_APPROVED", 7L,
                "Kampanya", 8L, PageRequest.of(0, 20));
    }

    @Test
    void donorCannotReadAuditRecords() {
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase("donor"))
                .thenReturn(Optional.of(wallet(KullaniciRol.BAGISCI)));

        assertThrows(AccessDeniedException.class, () -> service.filtrele(
                "donor", null, null, null, null, null, null,
                PageRequest.of(0, 10)));

        verifyNoInteractions(denetimRepository);
    }

    private Cuzdan wallet(KullaniciRol role) {
        var user = new com.proje.blokzincirbagisplatformu.model.Kullanici();
        user.setId(7L);
        user.setRol(role);
        user.setHesapDurumu(HesapDurumu.AKTIF);
        Cuzdan wallet = new Cuzdan();
        wallet.setCuzdanAdresi("0xverified");
        wallet.setDurum(CuzdanDurumu.DOGRULANDI);
        wallet.setKullanici(user);
        return wallet;
    }
}
