package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.request.KampanyaKararRequest;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.Kurum;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KampanyaDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KampanyaRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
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

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KampanyaServiceImplTest {

    @Mock
    private KampanyaRepository kampanyaRepository;
    @Mock
    private KurumRepository kurumRepository;
    @Mock
    private CuzdanRepository cuzdanRepository;
    @Mock
    private KullaniciRepository kullaniciRepository;
    @Mock
    private BildirimService bildirimService;
    @Mock
    private DenetimKaydiService denetimKaydiService;

    @InjectMocks
    private KampanyaServiceImpl kampanyaService;

    private Kullanici manager;
    private Kampanya campaign;

    @BeforeEach
    void setUp() {
        Kurum organization = new Kurum();
        organization.setId(11L);
        organization.setAktif(true);

        manager = new Kullanici();
        manager.setId(20L);
        manager.setRol(KullaniciRol.KURUM_YONETICISI);
        manager.setHesapDurumu(HesapDurumu.AKTIF);
        manager.setKurum(organization);

        Cuzdan wallet = new Cuzdan();
        wallet.setDurum(CuzdanDurumu.DOGRULANDI);
        wallet.setKullanici(manager);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase("0xmanager"))
                .thenReturn(Optional.of(wallet));

        campaign = new Kampanya();
        campaign.setId(30L);
        campaign.setKurum(organization);
        campaign.setDurum(KampanyaDurumu.TASLAK);
        campaign.setBitisTarihi(LocalDateTime.now().plusDays(1));
    }

    @Test
    void kurumYoneticisiKendiTaslaginiOnayaGonderebilir() {
        when(kampanyaRepository.findByIdWithLock(30L))
                .thenReturn(Optional.of(campaign));
        when(kampanyaRepository.save(any(Kampanya.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Kampanya result = kampanyaService.onayaGonder(30L, "0xmanager");

        assertEquals(KampanyaDurumu.ONAY_BEKLIYOR, result.getDurum());
        verify(denetimKaydiService).kayitOlustur(
                eq(20L), eq("KAMPANYA_ONAYA_GONDERILDI"), eq("Kampanya"),
                eq(30L), eq("TASLAK"), eq("ONAY_BEKLIYOR"), isNull());
    }

    @Test
    void kurumYoneticisiBaskaKurumKampanyasiniOnayaGonderemez() {
        Kurum otherOrganization = new Kurum();
        otherOrganization.setId(12L);
        campaign.setKurum(otherOrganization);
        when(kampanyaRepository.findByIdWithLock(30L))
                .thenReturn(Optional.of(campaign));

        assertThrows(AccessDeniedException.class, () ->
                kampanyaService.onayaGonder(30L, "0xmanager"));

        verify(kampanyaRepository, never()).save(any(Kampanya.class));
    }

    @Test
    void kurumYoneticisiOnayBekleyenKampanyayiAktiflestiremez() {
        campaign.setDurum(KampanyaDurumu.ONAY_BEKLIYOR);

        assertThrows(AccessDeniedException.class, () ->
                kampanyaService.kampanyaKarariVer(
                        30L,
                        new KampanyaKararRequest(KampanyaDurumu.AKTIF, null),
                        "0xmanager"));
    }
}
