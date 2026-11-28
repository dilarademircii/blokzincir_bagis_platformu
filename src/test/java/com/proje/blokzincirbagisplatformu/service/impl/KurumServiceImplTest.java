package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.request.KurumBasvuruKararRequest;
import com.proje.blokzincirbagisplatformu.dto.request.KurumRequest;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.KurumBasvurusu;
import com.proje.blokzincirbagisplatformu.model.enums.BildirimTuru;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.model.enums.KurumBasvuruDurumu;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import com.proje.blokzincirbagisplatformu.repository.KurumBasvurusuRepository;
import com.proje.blokzincirbagisplatformu.repository.KurumRepository;
import com.proje.blokzincirbagisplatformu.service.BildirimService;
import com.proje.blokzincirbagisplatformu.service.DenetimKaydiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KurumServiceImplTest {

    @Mock
    private KurumRepository kurumRepository;
    @Mock
    private KurumBasvurusuRepository basvuruRepository;
    @Mock
    private CuzdanRepository cuzdanRepository;
    @Mock
    private KullaniciRepository kullaniciRepository;
    @Mock
    private BildirimService bildirimService;
    @Mock
    private DenetimKaydiService denetimKaydiService;

    @InjectMocks
    private KurumServiceImpl kurumService;

    private Kullanici applicant;
    private Cuzdan verifiedWallet;

    @BeforeEach
    void setUp() {
        applicant = new Kullanici();
        applicant.setId(42L);
        applicant.setAd("Ada");
        applicant.setSoyad("Yilmaz");
        applicant.setRol(KullaniciRol.BAGISCI);
        applicant.setHesapDurumu(HesapDurumu.AKTIF);

        verifiedWallet = new Cuzdan();
        verifiedWallet.setCuzdanAdresi("0xverified");
        verifiedWallet.setDurum(CuzdanDurumu.DOGRULANDI);
        verifiedWallet.setKullanici(applicant);
    }

    @Test
    void kurumBasvurusuOlustururAktifDogrulanmisBagisciIcin() {
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase("0xverified"))
                .thenReturn(Optional.of(verifiedWallet));
        when(kurumRepository.existsByVergiNumarasi("12345")).thenReturn(false);
        when(basvuruRepository.existsByVergiNumarasiAndDurum(
                "12345", KurumBasvuruDurumu.BEKLEMEDE)).thenReturn(false);
        when(basvuruRepository.existsByBasvuran_IdAndDurum(
                42L, KurumBasvuruDurumu.BEKLEMEDE)).thenReturn(false);
        when(basvuruRepository.save(any(KurumBasvurusu.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        KurumBasvurusu result = kurumService.kurumBasvurusuOlustur(
                new KurumRequest(" Vakif ", " 12345 ", "Adres", null, null, null),
                "0xverified");

        assertEquals("Vakif", result.getKurumAdi());
        assertEquals("12345", result.getVergiNumarasi());
        assertEquals(KurumBasvuruDurumu.BEKLEMEDE, result.getDurum());
        assertEquals(applicant, result.getBasvuran());
    }

    @Test
    void dogrulanmamisCuzdanIleKurumBasvurusuEngellenir() {
        verifiedWallet.setDurum(CuzdanDurumu.DOGRULANMADI);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase("0xverified"))
                .thenReturn(Optional.of(verifiedWallet));

        assertThrows(AccessDeniedException.class, () ->
                kurumService.kurumBasvurusuOlustur(
                        new KurumRequest("Vakif", "12345", null, null, null, null),
                        "0xverified"));

        verifyNoInteractions(basvuruRepository);
    }

    @Test
    void onayBasvuranKullaniciyiKurumYoneticisiYapar() {
        KurumBasvurusu basvuru = new KurumBasvurusu();
        basvuru.setId(7L);
        basvuru.setKurumAdi("Vakif");
        basvuru.setVergiNumarasi("12345");
        basvuru.setBasvuran(applicant);
        basvuru.setDurum(KurumBasvuruDurumu.BEKLEMEDE);
        when(basvuruRepository.findByIdForUpdate(7L))
                .thenReturn(Optional.of(basvuru));
        Kullanici admin = new Kullanici();
        admin.setId(1L);
        admin.setRol(KullaniciRol.SISTEM_YONETICISI);
        admin.setHesapDurumu(HesapDurumu.AKTIF);
        Cuzdan adminWallet = new Cuzdan();
        adminWallet.setDurum(CuzdanDurumu.DOGRULANDI);
        adminWallet.setKullanici(admin);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase("0xadmin"))
                .thenReturn(Optional.of(adminWallet));
        when(kurumRepository.existsByVergiNumarasi("12345")).thenReturn(false);
        when(kurumRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(kullaniciRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(basvuruRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        KurumBasvurusu result = kurumService.basvuruKarariVer(
                7L, new KurumBasvuruKararRequest(
                        KurumBasvuruDurumu.ONAYLANDI, "Belgeler uygun"),
                "0xadmin");

        assertEquals(KurumBasvuruDurumu.ONAYLANDI, result.getDurum());
        assertEquals(KullaniciRol.KURUM_YONETICISI, applicant.getRol());
        assertEquals(42L, applicant.getId());
        assertEquals("Vakif", applicant.getKurum().getKurumAdi());
        verify(bildirimService).bildirimOlusturBirKez(
                eq(42L), anyString(), anyString(), eq(BildirimTuru.SISTEM),
                eq("KURUM_BASVURUSU_KARARI:7"));
    }

    @Test
    void retGerekcesiOlmadanKararVerilemez() {
        KurumBasvurusu basvuru = new KurumBasvurusu();
        basvuru.setDurum(KurumBasvuruDurumu.BEKLEMEDE);
        when(basvuruRepository.findByIdForUpdate(7L))
                .thenReturn(Optional.of(basvuru));
        Kullanici admin = new Kullanici();
        admin.setId(1L);
        admin.setRol(KullaniciRol.SISTEM_YONETICISI);
        admin.setHesapDurumu(HesapDurumu.AKTIF);
        Cuzdan adminWallet = new Cuzdan();
        adminWallet.setDurum(CuzdanDurumu.DOGRULANDI);
        adminWallet.setKullanici(admin);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase("0xadmin"))
                .thenReturn(Optional.of(adminWallet));

        assertThrows(IllegalArgumentException.class, () ->
                kurumService.basvuruKarariVer(
                        7L, new KurumBasvuruKararRequest(
                                KurumBasvuruDurumu.REDDEDILDI, "  "),
                        "0xadmin"));

        verifyNoInteractions(bildirimService);
    }
}
