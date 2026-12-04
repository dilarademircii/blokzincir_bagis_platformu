package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.request.HarcamaOnayRequest;
import com.proje.blokzincirbagisplatformu.controller.HarcamaOnayController;
import com.proje.blokzincirbagisplatformu.mapper.HarcamaOnayMapper;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kurum;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.Harcama;
import com.proje.blokzincirbagisplatformu.model.HarcamaOnay;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HarcamaDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.model.enums.OnayKarari;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.HarcamaOnayRepository;
import com.proje.blokzincirbagisplatformu.repository.HarcamaRepository;
import com.proje.blokzincirbagisplatformu.service.BildirimService;
import com.proje.blokzincirbagisplatformu.service.DenetimKaydiService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(org.mockito.junit.jupiter.MockitoExtension.class)
class HarcamaOnayServiceImplTest {

    private static final String WALLET_ADDRESS =
            "0x1111111111111111111111111111111111111111";

    @Mock
    private HarcamaOnayRepository harcamaOnayRepository;

    @Mock
    private HarcamaOnayMapper harcamaOnayMapper;

    @Mock
    private HarcamaRepository harcamaRepository;

    @Mock
    private CuzdanRepository cuzdanRepository;

    private HarcamaOnayServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new HarcamaOnayServiceImpl(
                harcamaOnayRepository,
                harcamaOnayMapper,
                harcamaRepository,
                cuzdanRepository,
                org.mockito.Mockito.mock(BildirimService.class),
                org.mockito.Mockito.mock(DenetimKaydiService.class)
        );
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void donorCannotReadApprovalRecords() {
        authenticate(
                KullaniciRol.BAGISCI,
                CuzdanDurumu.DOGRULANDI,
                HesapDurumu.AKTIF
        );

        for (Runnable read : readOperations()) {
            assertThrows(AccessDeniedException.class, read::run);
        }

        verifyNoInteractions(harcamaOnayRepository);
    }

    @Test
    void institutionManagerReadsOnlyApprovalRecordsFromTheirInstitution() {
        authenticateInstitutionManager(30L);
        when(harcamaOnayRepository
                .findByHarcama_IdAndHarcama_Kampanya_Kurum_Id(1L, 30L))
                .thenReturn(List.of());

        assertTrue(service.harcamaIdIleGetir(1L).isEmpty());

        verify(harcamaOnayRepository)
                .findByHarcama_IdAndHarcama_Kampanya_Kurum_Id(1L, 30L);
        verify(harcamaOnayRepository, org.mockito.Mockito.never())
                .findByHarcama_Id(1L);
    }

    @Test
    void institutionManagerUsesInstitutionScopeForEveryReadFilter() {
        authenticateInstitutionManager(30L);
        var pageable = PageRequest.of(0, 10);
        var start = LocalDateTime.now().minusDays(1);
        var end = LocalDateTime.now();

        when(harcamaOnayRepository
                .findByOnaylayan_IdAndHarcama_Kampanya_Kurum_Id(
                        40L,
                        30L,
                        pageable
                )).thenReturn(org.springframework.data.domain.Page.empty(pageable));
        when(harcamaOnayRepository
                .findByKararAndHarcama_Kampanya_Kurum_Id(
                        OnayKarari.ONAYLANDI,
                        30L,
                        pageable
                )).thenReturn(org.springframework.data.domain.Page.empty(pageable));
        when(harcamaOnayRepository
                .findByHarcama_IdAndKararAndHarcama_Kampanya_Kurum_Id(
                        1L,
                        OnayKarari.ONAYLANDI,
                        30L
                )).thenReturn(List.of());
        when(harcamaOnayRepository
                .existsByHarcama_IdAndOnaylayan_IdAndHarcama_Kampanya_Kurum_Id(
                        1L,
                        40L,
                        30L
                )).thenReturn(false);
        when(harcamaOnayRepository
                .existsByHarcama_IdAndOnaylayan_IdAndKararAndHarcama_Kampanya_Kurum_Id(
                        1L,
                        40L,
                        OnayKarari.ONAYLANDI,
                        30L
                )).thenReturn(false);
        when(harcamaOnayRepository
                .countByHarcama_IdAndKararAndHarcama_Kampanya_Kurum_Id(
                        1L,
                        OnayKarari.ONAYLANDI,
                        30L
                )).thenReturn(0L);
        when(harcamaOnayRepository
                .findByOnayTarihiBetweenAndHarcama_Kampanya_Kurum_Id(
                        start,
                        end,
                        30L,
                        pageable
                )).thenReturn(org.springframework.data.domain.Page.empty(pageable));
        when(harcamaOnayRepository
                .harcamaOnayGecmisiniKurumIcinGetir(1L, 30L))
                .thenReturn(List.of());
        when(harcamaOnayRepository
                .kullaniciOnayGecmisiniKurumIcinGetir(40L, 30L, pageable))
                .thenReturn(org.springframework.data.domain.Page.empty(pageable));

        service.onaylayanIdIleGetir(40L, pageable);
        service.kararIleGetir(OnayKarari.ONAYLANDI, pageable);
        service.harcamaVeKararIleGetir(1L, OnayKarari.ONAYLANDI);
        service.kullaniciHarcamayiDegerlendirmisMi(1L, 40L);
        service.kullaniciKarariVarMi(1L, 40L, OnayKarari.ONAYLANDI);
        service.harcamaKararSayisi(1L, OnayKarari.ONAYLANDI);
        service.tarihAraligiIleGetir(start, end, pageable);
        service.harcamaOnayGecmisiniGetir(1L);
        service.kullaniciOnayGecmisiniGetir(40L, pageable);

        verify(harcamaOnayRepository).findByOnaylayan_IdAndHarcama_Kampanya_Kurum_Id(
                40L,
                30L,
                pageable
        );
        verify(harcamaOnayRepository).findByKararAndHarcama_Kampanya_Kurum_Id(
                OnayKarari.ONAYLANDI,
                30L,
                pageable
        );
        verify(harcamaOnayRepository)
                .findByHarcama_IdAndKararAndHarcama_Kampanya_Kurum_Id(
                        1L,
                        OnayKarari.ONAYLANDI,
                        30L
                );
        verify(harcamaOnayRepository)
                .existsByHarcama_IdAndOnaylayan_IdAndHarcama_Kampanya_Kurum_Id(
                        1L,
                        40L,
                        30L
                );
        verify(harcamaOnayRepository)
                .existsByHarcama_IdAndOnaylayan_IdAndKararAndHarcama_Kampanya_Kurum_Id(
                        1L,
                        40L,
                        OnayKarari.ONAYLANDI,
                        30L
                );
        verify(harcamaOnayRepository)
                .countByHarcama_IdAndKararAndHarcama_Kampanya_Kurum_Id(
                        1L,
                        OnayKarari.ONAYLANDI,
                        30L
                );
        verify(harcamaOnayRepository)
                .findByOnayTarihiBetweenAndHarcama_Kampanya_Kurum_Id(
                        start,
                        end,
                        30L,
                        pageable
                );
        verify(harcamaOnayRepository)
                .harcamaOnayGecmisiniKurumIcinGetir(1L, 30L);
        verify(harcamaOnayRepository)
                .kullaniciOnayGecmisiniKurumIcinGetir(40L, 30L, pageable);
        verify(harcamaOnayRepository, never()).findByKarar(
                OnayKarari.ONAYLANDI,
                pageable
        );
    }

    @Test
    void systemAdministratorAndAuditorCanReadApprovalRecords() {
        for (KullaniciRol role : List.of(
                KullaniciRol.SISTEM_YONETICISI,
                KullaniciRol.DENETCI
        )) {
            authenticate(role, CuzdanDurumu.DOGRULANDI, HesapDurumu.AKTIF);
            when(harcamaOnayRepository.findByHarcama_Id(1L))
                    .thenReturn(List.of());

            assertTrue(service.harcamaIdIleGetir(1L).isEmpty());
        }
        verify(harcamaOnayRepository, times(2)).findByHarcama_Id(1L);
    }

    @Test
    void inactiveAccountOrUnverifiedWalletCannotReadApprovalRecords() {
        authenticate(
                KullaniciRol.SISTEM_YONETICISI,
                CuzdanDurumu.DOGRULANMADI,
                HesapDurumu.AKTIF
        );
        assertThrows(
                AccessDeniedException.class,
                () -> service.harcamaIdIleGetir(1L)
        );

        authenticate(
                KullaniciRol.DENETCI,
                CuzdanDurumu.DOGRULANDI,
                HesapDurumu.PASIF
        );
        assertThrows(
                AccessDeniedException.class,
                () -> service.harcamaIdIleGetir(1L)
        );

        verifyNoInteractions(harcamaOnayRepository);
    }

    @Test
    void getEndpointsAllowReadRolesButPostExcludesAuditorAndDonor() {
        List<java.lang.reflect.Method> getMethods = Arrays.stream(
                        HarcamaOnayController.class.getDeclaredMethods()
                )
                .filter(method -> method.isAnnotationPresent(GetMapping.class))
                .toList();

        assertEquals(10, getMethods.size());
        for (java.lang.reflect.Method method : getMethods) {
            PreAuthorize authorization =
                    method.getAnnotation(PreAuthorize.class);
            assertEquals(
                    "hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI', 'DENETCI')",
                    authorization == null ? null : authorization.value(),
                    method.getName()
            );
        }

        java.lang.reflect.Method postMethod = Arrays.stream(
                        HarcamaOnayController.class.getDeclaredMethods()
                )
                .filter(method -> method.isAnnotationPresent(
                        org.springframework.web.bind.annotation.PostMapping.class
                ))
                .findFirst()
                .orElseThrow();
        assertEquals(
                "hasAnyRole('SISTEM_YONETICISI', 'KURUM_YONETICISI')",
                postMethod.getAnnotation(PreAuthorize.class).value()
        );
    }

    @Test
    void institutionManagerCannotDecideOnAnotherInstitutionsExpense() {
        authenticateInstitutionManager(30L);

        Kurum otherInstitution = new Kurum();
        otherInstitution.setId(31L);
        Kampanya campaign = new Kampanya();
        campaign.setKurum(otherInstitution);
        Harcama expense = new Harcama();
        expense.setId(1L);
        expense.setKampanya(campaign);
        expense.setDurum(HarcamaDurumu.BEKLEMEDE);
        when(harcamaRepository.harcamayiKilitliGetir(1L))
                .thenReturn(Optional.of(expense));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.harcamaKarariVer(
                        new HarcamaOnayRequest(
                                1L,
                                OnayKarari.ONAYLANDI,
                                "decision"
                        ),
                        WALLET_ADDRESS
                )
        );

        verify(harcamaOnayRepository, never()).save(any());
    }

    @Test
    void expenseCreatorCannotApproveTheirOwnExpense() {
        authenticateInstitutionManager(30L, 40L);
        Harcama expense = harcama(1L, 30L, 40L);
        when(harcamaRepository.harcamayiKilitliGetir(1L))
                .thenReturn(Optional.of(expense));

        assertThrows(
                AccessDeniedException.class,
                () -> service.harcamaKarariVer(
                        new HarcamaOnayRequest(
                                1L,
                                OnayKarari.ONAYLANDI,
                                "decision"
                        ),
                        WALLET_ADDRESS
                )
        );

        verify(harcamaOnayRepository, never()).save(any());
        verify(harcamaRepository, never()).save(any());
    }

    @Test
    void differentInstitutionManagerCanApproveExpense() {
        authenticateInstitutionManager(30L, 40L);
        Harcama expense = harcama(1L, 30L, 41L);
        HarcamaOnayRequest request = new HarcamaOnayRequest(
                1L,
                OnayKarari.ONAYLANDI,
                "decision"
        );
        HarcamaOnay approval = new HarcamaOnay();
        when(harcamaRepository.harcamayiKilitliGetir(1L))
                .thenReturn(Optional.of(expense));
        when(harcamaOnayMapper.requestToEntity(request)).thenReturn(approval);
        when(harcamaOnayRepository.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.harcamaKarariVer(request, WALLET_ADDRESS);

        assertEquals(HarcamaDurumu.ONAYLANDI, expense.getDurum());
        verify(harcamaRepository).save(expense);
        verify(harcamaOnayRepository).save(approval);
    }

    private List<Runnable> readOperations() {
        return List.of(
                () -> service.harcamaIdIleGetir(1L),
                () -> service.onaylayanIdIleGetir(1L, PageRequest.of(0, 10)),
                () -> service.kararIleGetir(
                        OnayKarari.ONAYLANDI,
                        PageRequest.of(0, 10)
                ),
                () -> service.harcamaVeKararIleGetir(
                        1L,
                        OnayKarari.ONAYLANDI
                ),
                () -> service.kullaniciHarcamayiDegerlendirmisMi(1L, 1L),
                () -> service.kullaniciKarariVarMi(
                        1L,
                        1L,
                        OnayKarari.ONAYLANDI
                ),
                () -> service.harcamaKararSayisi(
                        1L,
                        OnayKarari.ONAYLANDI
                ),
                () -> service.tarihAraligiIleGetir(
                        LocalDateTime.now().minusDays(1),
                        LocalDateTime.now(),
                        PageRequest.of(0, 10)
                ),
                () -> service.harcamaOnayGecmisiniGetir(1L),
                () -> service.kullaniciOnayGecmisiniGetir(
                        1L,
                        PageRequest.of(0, 10)
                )
        );
    }

    private void authenticate(
            KullaniciRol role,
            CuzdanDurumu walletStatus,
            HesapDurumu accountStatus
    ) {
        Kullanici user = new Kullanici();
        user.setRol(role);
        user.setHesapDurumu(accountStatus);
        authenticate(user, walletStatus);
    }

    private void authenticateInstitutionManager(Long institutionId) {
        authenticateInstitutionManager(institutionId, null);
    }

    private void authenticateInstitutionManager(
            Long institutionId, Long userId) {
        Kullanici user = new Kullanici();
        user.setId(userId);
        user.setRol(KullaniciRol.KURUM_YONETICISI);
        user.setHesapDurumu(HesapDurumu.AKTIF);
        Kurum institution = new Kurum();
        institution.setId(institutionId);
        user.setKurum(institution);
        authenticate(user, CuzdanDurumu.DOGRULANDI);
    }

    private Harcama harcama(
            Long expenseId, Long institutionId, Long creatorId) {
        Kullanici creator = new Kullanici();
        creator.setId(creatorId);
        Kurum institution = new Kurum();
        institution.setId(institutionId);
        Kampanya campaign = new Kampanya();
        campaign.setKurum(institution);
        Harcama expense = new Harcama();
        expense.setId(expenseId);
        expense.setOlusturan(creator);
        expense.setKampanya(campaign);
        expense.setDurum(HarcamaDurumu.BEKLEMEDE);
        return expense;
    }

    private void authenticate(Kullanici user, CuzdanDurumu walletStatus) {
        Cuzdan wallet = new Cuzdan();
        wallet.setCuzdanAdresi(WALLET_ADDRESS);
        wallet.setDurum(walletStatus);
        wallet.setKullanici(user);

        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(WALLET_ADDRESS))
                .thenReturn(Optional.of(wallet));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        WALLET_ADDRESS,
                        null,
                        List.of()
                )
        );
    }
}
