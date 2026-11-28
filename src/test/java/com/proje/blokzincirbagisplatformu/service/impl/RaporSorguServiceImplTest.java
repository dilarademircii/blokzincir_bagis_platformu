package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.Kurum;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.dto.response.RaporOzetResponse;
import com.proje.blokzincirbagisplatformu.repository.BagisRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.HarcamaRepository;
import com.proje.blokzincirbagisplatformu.repository.KampanyaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RaporSorguServiceImplTest {

    private BagisRepository bagisRepository;
    private HarcamaRepository harcamaRepository;
    private CuzdanRepository cuzdanRepository;
    private KampanyaRepository kampanyaRepository;
    private RaporSorguServiceImpl service;

    @BeforeEach
    void setUp() {
        bagisRepository = mock(BagisRepository.class);
        harcamaRepository = mock(HarcamaRepository.class);
        cuzdanRepository = mock(CuzdanRepository.class);
        kampanyaRepository = mock(KampanyaRepository.class);
        service = new RaporSorguServiceImpl(
                bagisRepository, harcamaRepository,
                cuzdanRepository, kampanyaRepository);
    }

    @Test
    void donorReportUsesOnlyAuthenticatedDonorId() {
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase("donor"))
                .thenReturn(Optional.of(wallet(
                        KullaniciRol.BAGISCI, 9L, null)));
        when(bagisRepository.raporOzetiniGetir(
                any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(java.util.List.of());
        RaporOzetResponse report =
                service.ozetGetir("donor", null, null, null);

        verify(bagisRepository).raporOzetiniGetir(
                eq(9L), isNull(), isNull(), isNull(), isNull(),
                any(), any(), any(), any());
        assertTrue(report.harcamalar().isEmpty());
        verifyNoInteractions(harcamaRepository);
    }

    @Test
    void institutionManagerCannotQueryAnotherInstitutionsCampaign() {
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase("manager"))
                .thenReturn(Optional.of(wallet(
                        KullaniciRol.KURUM_YONETICISI, 10L, 30L)));
        Kurum otherInstitution = new Kurum();
        otherInstitution.setId(31L);
        Kampanya campaign = new Kampanya();
        campaign.setKurum(otherInstitution);
        when(kampanyaRepository.kurumuylaBirlikteBul(4L))
                .thenReturn(Optional.of(campaign));

        assertThrows(AccessDeniedException.class, () ->
                service.ozetGetir("manager", 4L, null, null));

        verifyNoInteractions(bagisRepository, harcamaRepository);
    }

    private Cuzdan wallet(
            KullaniciRol role, Long userId, Long institutionId) {
        var user = new com.proje.blokzincirbagisplatformu.model.Kullanici();
        user.setId(userId);
        user.setRol(role);
        user.setHesapDurumu(HesapDurumu.AKTIF);
        if (institutionId != null) {
            Kurum institution = new Kurum();
            institution.setId(institutionId);
            user.setKurum(institution);
        }
        Cuzdan wallet = new Cuzdan();
        wallet.setDurum(CuzdanDurumu.DOGRULANDI);
        wallet.setKullanici(user);
        return wallet;
    }
}
