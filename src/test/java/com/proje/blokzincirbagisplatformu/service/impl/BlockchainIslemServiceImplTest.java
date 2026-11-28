package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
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
    private final BlockchainIslemServiceImpl service =
            new BlockchainIslemServiceImpl(
                    blockchainIslemRepository, cuzdanRepository);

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

    private void authenticateAs(KullaniciRol role) {
        Kullanici user = new Kullanici();
        user.setRol(role);
        user.setHesapDurumu(HesapDurumu.AKTIF);

        Cuzdan wallet = new Cuzdan();
        wallet.setCuzdanAdresi("0x1111111111111111111111111111111111111111");
        wallet.setDurum(CuzdanDurumu.DOGRULANDI);
        wallet.setKullanici(user);

        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(
                wallet.getCuzdanAdresi())).thenReturn(Optional.of(wallet));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        wallet.getCuzdanAdresi(), "ignored", List.of()));
    }
}
