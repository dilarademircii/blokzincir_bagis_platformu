package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Bagis;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.Kurum;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.BagisRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class BlockchainIslemServiceImplTest {

    private final BlockchainIslemRepository blockchainIslemRepository =
            mock(BlockchainIslemRepository.class);
    private final CuzdanRepository cuzdanRepository =
            mock(CuzdanRepository.class);
    private final BagisRepository bagisRepository =
            mock(BagisRepository.class);
    private final BlockchainIslemServiceImpl service =
            new BlockchainIslemServiceImpl(
                    blockchainIslemRepository, cuzdanRepository,
                    bagisRepository);

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void regularDonorCannotReadGlobalBlockchainTransactions() {
        authenticateAs(KullaniciRol.BAGISCI);

        assertThrows(AccessDeniedException.class,
                () -> service.chainIdIleGetir(11155111L, PageRequest.of(0, 10)));

        verifyNoInteractions(blockchainIslemRepository);
    }

    @Test
    void institutionManagerCannotReadGlobalBlockchainTransactions() {
        authenticateAs(KullaniciRol.KURUM_YONETICISI);

        assertThrows(AccessDeniedException.class,
                () -> service.chainIdIleGetir(11155111L, PageRequest.of(0, 10)));

        verifyNoInteractions(blockchainIslemRepository);
    }

    @Test
    void activeVerifiedAuditorCanReadBlockchainTransactions() {
        authenticateAs(KullaniciRol.DENETCI);
        when(blockchainIslemRepository.findByChainId(
                eq(11155111L), any())).thenReturn(Page.empty());

        Page<?> result = service.chainIdIleGetir(
                11155111L, PageRequest.of(0, 10));

        assertEquals(0, result.getTotalElements());
        verify(blockchainIslemRepository).findByChainId(
                eq(11155111L), any());
    }

    @Test
    void activeVerifiedSystemAdministratorCanReadBlockchainTransactions() {
        authenticateAs(KullaniciRol.SISTEM_YONETICISI);
        when(blockchainIslemRepository.findByChainId(
                eq(11155111L), any())).thenReturn(Page.empty());

        Page<?> result = service.chainIdIleGetir(
                11155111L, PageRequest.of(0, 10));

        assertEquals(0, result.getTotalElements());
        verify(blockchainIslemRepository).findByChainId(
                eq(11155111L), any());
    }

    @Test
    void donorCanReadOnlyOwnDonationBlockchainTransactions() {
        Kullanici donor = authenticateAs(KullaniciRol.BAGISCI);
        Bagis donation = donation(donor, 22L);
        when(bagisRepository.findById(22L))
                .thenReturn(Optional.of(donation));
        when(blockchainIslemRepository.findByBagis_Id(22L))
                .thenReturn(List.of());

        assertEquals(List.of(), service.bagisIdIleGetir(22L));

        verify(blockchainIslemRepository).findByBagis_Id(22L);
    }

    @Test
    void donorCannotReadAnotherDonorsBlockchainTransactions() {
        Kullanici caller = authenticateAs(KullaniciRol.BAGISCI);
        Kullanici anotherDonor = new Kullanici();
        anotherDonor.setId(caller.getId() + 1);
        when(bagisRepository.findById(22L))
                .thenReturn(Optional.of(donation(anotherDonor, 22L)));

        assertThrows(AccessDeniedException.class,
                () -> service.bagisIdIleGetir(22L));

        verifyNoInteractions(blockchainIslemRepository);
    }

    @Test
    void institutionManagerCanReadDonationForOwnInstitutionOnly() {
        Kullanici manager = authenticateAs(
                KullaniciRol.KURUM_YONETICISI, 10L);
        when(bagisRepository.findById(22L))
                .thenReturn(Optional.of(donation(manager, 22L)));
        when(blockchainIslemRepository.findByBagis_Id(22L))
                .thenReturn(List.of());

        assertEquals(List.of(), service.bagisIdIleGetir(22L));

        when(bagisRepository.findById(23L))
                .thenReturn(Optional.of(donation(manager, 23L, 11L)));
        assertThrows(AccessDeniedException.class,
                () -> service.bagisIdIleGetir(23L));
        verify(blockchainIslemRepository, never()).findByBagis_Id(23L);
    }

    @Test
    void auditorAndSystemAdministratorCanReadAnyDonationTransactions() {
        for (KullaniciRol role : List.of(
                KullaniciRol.DENETCI,
                KullaniciRol.SISTEM_YONETICISI)) {
            clearInvocations(blockchainIslemRepository, bagisRepository);
            Kullanici user = authenticateAs(role);
            when(bagisRepository.findById(22L))
                    .thenReturn(Optional.of(donation(user, 22L)));
            when(blockchainIslemRepository.findByBagis_Id(22L))
                    .thenReturn(List.of());

            assertEquals(List.of(), service.bagisIdIleGetir(22L));
            verify(blockchainIslemRepository).findByBagis_Id(22L);
            SecurityContextHolder.clearContext();
        }
    }

    private Kullanici authenticateAs(KullaniciRol role) {
        return authenticateAs(role, 10L);
    }

    private Kullanici authenticateAs(KullaniciRol role, Long institutionId) {
        Kullanici user = new Kullanici();
        user.setId(5L);
        user.setRol(role);
        user.setHesapDurumu(HesapDurumu.AKTIF);
        if (role == KullaniciRol.KURUM_YONETICISI) {
            Kurum institution = new Kurum();
            institution.setId(institutionId);
            user.setKurum(institution);
        }

        Cuzdan wallet = new Cuzdan();
        wallet.setCuzdanAdresi("0x1111111111111111111111111111111111111111");
        wallet.setDurum(CuzdanDurumu.DOGRULANDI);
        wallet.setKullanici(user);

        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(
                wallet.getCuzdanAdresi())).thenReturn(Optional.of(wallet));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        wallet.getCuzdanAdresi(), "ignored", List.of()));
        return user;
    }

    private Bagis donation(Kullanici donor, Long donationId) {
        return donation(donor, donationId, 10L);
    }

    private Bagis donation(
            Kullanici donor, Long donationId, Long institutionId) {
        Kurum institution = new Kurum();
        institution.setId(institutionId);
        Kampanya campaign = new Kampanya();
        campaign.setKurum(institution);
        Bagis donation = new Bagis();
        donation.setId(donationId);
        donation.setBagisci(donor);
        donation.setKampanya(campaign);
        return donation;
    }
}
