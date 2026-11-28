package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kurum;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.Tedarikci;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.TedarikciRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TedarikciServiceImplTest {

    private static final String WALLET =
            "0x1111111111111111111111111111111111111111";
    private static final long OWN_INSTITUTION = 30L;
    private static final long OTHER_INSTITUTION = 31L;

    @Mock
    private TedarikciRepository tedarikciRepository;

    @Mock
    private CuzdanRepository cuzdanRepository;

    private TedarikciServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new TedarikciServiceImpl(
                tedarikciRepository, cuzdanRepository);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void institutionManagerListsOnlyOwnInstitutionAndUnscopedSuppliers() {
        authenticate(KullaniciRol.KURUM_YONETICISI, OWN_INSTITUTION);
        when(tedarikciRepository.findByKurum_IdOrKurumIsNull(OWN_INSTITUTION))
                .thenReturn(List.of());

        assertTrue(service.tumunuGetir().isEmpty());

        verify(tedarikciRepository)
                .findByKurum_IdOrKurumIsNull(OWN_INSTITUTION);
        verify(tedarikciRepository, never()).findAll();
    }

    @Test
    void institutionManagerCannotReadForeignInstitutionSupplier() {
        authenticate(KullaniciRol.KURUM_YONETICISI, OWN_INSTITUTION);
        when(tedarikciRepository.findById(8L))
                .thenReturn(Optional.of(supplier(OTHER_INSTITUTION)));

        assertTrue(service.idIleGetir(8L).isEmpty());
    }

    @Test
    void managerCannotUpdateForeignSupplier() {
        authenticate(KullaniciRol.KURUM_YONETICISI, OWN_INSTITUTION);
        Tedarikci foreignSupplier = supplier(OTHER_INSTITUTION);
        foreignSupplier.setId(8L);
        when(tedarikciRepository.findById(8L))
                .thenReturn(Optional.of(foreignSupplier));

        assertThrows(AccessDeniedException.class,
                () -> service.kaydet(foreignSupplier));
        verify(tedarikciRepository, never()).save(any());
    }

    @Test
    void administratorsAndAuditorsCanReadAcrossInstitutions() {
        for (KullaniciRol role : List.of(
                KullaniciRol.SISTEM_YONETICISI,
                KullaniciRol.DENETCI)) {
            SecurityContextHolder.clearContext();
            authenticate(role, null);
            when(tedarikciRepository.findAll()).thenReturn(List.of());

            assertTrue(service.tumunuGetir().isEmpty());
        }

        verify(tedarikciRepository, times(2)).findAll();
    }

    @Test
    void donorCannotReadOrMutateSuppliers() {
        authenticate(KullaniciRol.BAGISCI, null);

        assertThrows(AccessDeniedException.class, service::tumunuGetir);
        assertThrows(AccessDeniedException.class,
                () -> service.kaydet(new Tedarikci()));
        verifyNoInteractions(tedarikciRepository);
    }

    @Test
    void auditorCannotMutateSuppliers() {
        authenticate(KullaniciRol.DENETCI, null);

        assertThrows(AccessDeniedException.class,
                () -> service.kaydet(new Tedarikci()));
        assertThrows(AccessDeniedException.class,
                () -> service.durumGuncelle(8L, false));
        verifyNoInteractions(tedarikciRepository);
    }

    private void authenticate(KullaniciRol role, Long institutionId) {
        Kullanici user = new Kullanici();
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
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(WALLET))
                .thenReturn(Optional.of(wallet));

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        WALLET,
                        null,
                        List.of(new SimpleGrantedAuthority(
                                "ROLE_" + role.name()))));
    }

    private Tedarikci supplier(Long institutionId) {
        Kurum institution = new Kurum();
        institution.setId(institutionId);
        Tedarikci supplier = new Tedarikci();
        supplier.setKurum(institution);
        return supplier;
    }
}
