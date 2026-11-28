package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.KurumBasvuruBelgesi;
import com.proje.blokzincirbagisplatformu.model.KurumBasvurusu;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.model.enums.KurumBasvuruDurumu;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KanitBelgesiRepository;
import com.proje.blokzincirbagisplatformu.repository.KurumBasvuruBelgesiRepository;
import com.proje.blokzincirbagisplatformu.repository.KurumBasvurusuRepository;
import com.proje.blokzincirbagisplatformu.service.KanitBelgesiDosyaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class KurumBasvuruBelgesiServiceImplTest {

    private static final String APPLICANT_WALLET =
            "0x1111111111111111111111111111111111111111";
    private static final String OTHER_WALLET =
            "0x2222222222222222222222222222222222222222";
    private KurumBasvuruBelgesiRepository belgeRepository;
    private KurumBasvurusuRepository basvuruRepository;
    private CuzdanRepository cuzdanRepository;
    private KanitBelgesiRepository kanitBelgesiRepository;
    private KanitBelgesiDosyaService dosyaService;
    private KurumBasvuruBelgesiServiceImpl service;
    private Kullanici applicant;
    private KurumBasvurusu application;

    @BeforeEach
    void setUp() {
        belgeRepository = mock(KurumBasvuruBelgesiRepository.class);
        basvuruRepository = mock(KurumBasvurusuRepository.class);
        cuzdanRepository = mock(CuzdanRepository.class);
        kanitBelgesiRepository = mock(KanitBelgesiRepository.class);
        dosyaService = mock(KanitBelgesiDosyaService.class);
        service = new KurumBasvuruBelgesiServiceImpl(
                belgeRepository, basvuruRepository, cuzdanRepository,
                kanitBelgesiRepository, dosyaService);

        applicant = user(2L, KullaniciRol.BAGISCI);
        application = new KurumBasvurusu();
        application.setId(8L);
        application.setBasvuran(applicant);
        application.setDurum(KurumBasvuruDurumu.BEKLEMEDE);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(APPLICANT_WALLET))
                .thenReturn(Optional.of(verifiedWallet(applicant)));
        when(basvuruRepository.findById(8L))
                .thenReturn(Optional.of(application));
    }

    @Test
    void ownerCanUploadToTheirPendingApplication() {
        when(dosyaService.dosyaKaydet(any())).thenReturn(
                new KanitBelgesiDosyaService.KaydedilenDosya(
                        "registration.pdf", "uuid.pdf", "hash"));
        when(belgeRepository.existsByDosyaHash("hash")).thenReturn(false);
        when(kanitBelgesiRepository.existsByDosyaHash("hash"))
                .thenReturn(false);
        when(belgeRepository.saveAndFlush(any()))
                .thenAnswer(call -> call.getArgument(0));

        var result = service.belgeYukle(
                8L,
                new MockMultipartFile(
                        "dosya", "registration.pdf", "application/pdf",
                        "%PDF-content".getBytes()),
                APPLICANT_WALLET);

        assertEquals(8L, result.basvuruId());
        assertEquals("registration.pdf", result.dosyaAdi());
        verify(belgeRepository).saveAndFlush(any(KurumBasvuruBelgesi.class));
    }

    @Test
    void anotherApplicantCannotUploadOrListApplicationDocuments() {
        Kullanici other = user(3L, KullaniciRol.BAGISCI);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(OTHER_WALLET))
                .thenReturn(Optional.of(verifiedWallet(other)));

        assertThrows(AccessDeniedException.class, () -> service.belgeYukle(
                8L,
                new MockMultipartFile("dosya", "registration.pdf",
                        "application/pdf", "%PDF-content".getBytes()),
                OTHER_WALLET));
        assertThrows(AccessDeniedException.class, () ->
                service.basvuruBelgeleriniGetir(8L, OTHER_WALLET));

        verifyNoInteractions(dosyaService);
        verifyNoInteractions(belgeRepository);
    }

    @Test
    void onlySystemAdministratorCanReadAnotherApplicantsDocuments() {
        when(belgeRepository
                .findByBasvuru_IdOrderByYuklenmeTarihiAsc(8L))
                .thenReturn(List.of());
        Kullanici admin = user(1L, KullaniciRol.SISTEM_YONETICISI);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase("0xadmin"))
                .thenReturn(Optional.of(verifiedWallet(admin)));

        assertEquals(List.of(),
                service.basvuruBelgeleriniGetir(8L, "0xadmin"));
        verify(belgeRepository)
                .findByBasvuru_IdOrderByYuklenmeTarihiAsc(8L);
    }

    @Test
    void processedApplicationCannotReceiveAdditionalDocuments() {
        application.setDurum(KurumBasvuruDurumu.ONAYLANDI);

        assertThrows(AccessDeniedException.class, () ->
                service.belgeYukle(
                        8L,
                        new MockMultipartFile("dosya", "registration.pdf",
                                "application/pdf",
                                "%PDF-content".getBytes()),
                        APPLICANT_WALLET));
        verifyNoInteractions(dosyaService);
    }

    private Kullanici user(Long id, KullaniciRol role) {
        Kullanici user = new Kullanici();
        user.setId(id);
        user.setRol(role);
        user.setHesapDurumu(HesapDurumu.AKTIF);
        return user;
    }

    private Cuzdan verifiedWallet(Kullanici user) {
        Cuzdan wallet = new Cuzdan();
        wallet.setCuzdanAdresi(APPLICANT_WALLET);
        wallet.setDurum(CuzdanDurumu.DOGRULANDI);
        wallet.setKullanici(user);
        return wallet;
    }
}
