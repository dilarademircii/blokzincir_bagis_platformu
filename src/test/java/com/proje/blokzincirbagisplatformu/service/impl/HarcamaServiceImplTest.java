package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Harcama;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.Kurum;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemTuru;
import com.proje.blokzincirbagisplatformu.model.enums.HarcamaDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.BagisRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.HarcamaRepository;
import com.proje.blokzincirbagisplatformu.repository.KanitBelgesiRepository;
import com.proje.blokzincirbagisplatformu.repository.KampanyaRepository;
import com.proje.blokzincirbagisplatformu.repository.TedarikciRepository;
import com.proje.blokzincirbagisplatformu.mapper.HarcamaMapper;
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
class HarcamaServiceImplTest {

    @Mock
    private HarcamaRepository harcamaRepository;
    @Mock
    private CuzdanRepository cuzdanRepository;
    @Mock
    private KampanyaRepository kampanyaRepository;
    @Mock
    private TedarikciRepository tedarikciRepository;
    @Mock
    private BagisRepository bagisRepository;
    @Mock
    private BlockchainIslemRepository blockchainIslemRepository;
    @Mock
    private HarcamaMapper harcamaMapper;
    @Mock
    private KanitBelgesiRepository kanitBelgesiRepository;
    @Mock
    private BildirimService bildirimService;
    @Mock
    private DenetimKaydiService denetimKaydiService;

    @InjectMocks
    private HarcamaServiceImpl harcamaService;

    private Kullanici manager;
    private Harcama expense;

    @BeforeEach
    void setUp() {
        Kurum organization = new Kurum();
        organization.setId(8L);

        manager = new Kullanici();
        manager.setId(17L);
        manager.setKurum(organization);
        manager.setRol(KullaniciRol.KURUM_YONETICISI);
        manager.setHesapDurumu(HesapDurumu.AKTIF);

        Cuzdan wallet = new Cuzdan();
        wallet.setDurum(CuzdanDurumu.DOGRULANDI);
        wallet.setKullanici(manager);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase("0xmanager"))
                .thenReturn(Optional.of(wallet));

        Kullanici creator = new Kullanici();
        creator.setId(22L);
        Kampanya campaign = new Kampanya();
        campaign.setId(33L);
        campaign.setKurum(organization);
        expense = new Harcama();
        expense.setId(44L);
        expense.setKampanya(campaign);
        expense.setOlusturan(creator);
        expense.setDurum(HarcamaDurumu.ONAYLANDI);
    }

    @Test
    void onaylanmisKendiKurumHarcamasiKanitiIleGerceklesmisIsaretlenir() {
        when(harcamaRepository.harcamayiKilitliGetir(44L))
                .thenReturn(Optional.of(expense));
        when(kanitBelgesiRepository.existsByHarcama_Id(44L))
                .thenReturn(true);
        when(blockchainIslemRepository
                .existsByHarcama_IdAndIslemTuruAndDurum(
                        44L,
                        BlockchainIslemTuru.HARCAMA,
                        BlockchainIslemDurumu.ONAYLANDI))
                .thenReturn(true);
        when(harcamaRepository.harcamaDetayiniGetir(44L))
                .thenReturn(Optional.of(expense));

        Harcama result = harcamaService.gerceklesmisOlarakIsaretle(
                44L, "0xmanager");

        assertEquals(HarcamaDurumu.GERCEKLESTI, result.getDurum());
        verify(denetimKaydiService).kayitOlustur(
                eq(17L), eq("HARCAMA_GERCEKLESTI_OLARAK_ISARETLENDI"),
                eq("Harcama"), eq(44L), eq("ONAYLANDI"),
                eq("GERCEKLESTI"), isNull());
    }

    @Test
    void expenseCannotBeMarkedCompleteWithoutConfirmedChainEvent() {
        when(harcamaRepository.harcamayiKilitliGetir(44L))
                .thenReturn(Optional.of(expense));
        when(blockchainIslemRepository
                .existsByHarcama_IdAndIslemTuruAndDurum(
                        44L,
                        BlockchainIslemTuru.HARCAMA,
                        BlockchainIslemDurumu.ONAYLANDI))
                .thenReturn(false);

        assertThrows(IllegalArgumentException.class, () ->
                harcamaService.gerceklesmisOlarakIsaretle(
                        44L, "0xmanager"));
        verify(kanitBelgesiRepository, never())
                .existsByHarcama_Id(anyLong());
        verify(harcamaRepository, never()).save(any(Harcama.class));
    }

    @Test
    void kanitOlmadanHarcamaGerceklesmisIsaretlenemez() {
        when(harcamaRepository.harcamayiKilitliGetir(44L))
                .thenReturn(Optional.of(expense));
        when(blockchainIslemRepository
                .existsByHarcama_IdAndIslemTuruAndDurum(
                        44L,
                        BlockchainIslemTuru.HARCAMA,
                        BlockchainIslemDurumu.ONAYLANDI))
                .thenReturn(true);
        when(kanitBelgesiRepository.existsByHarcama_Id(44L))
                .thenReturn(false);

        assertThrows(IllegalArgumentException.class, () ->
                harcamaService.gerceklesmisOlarakIsaretle(
                        44L, "0xmanager"));

        verify(harcamaRepository, never()).save(any(Harcama.class));
    }

    @Test
    void kurumYoneticisiBaskaKurumHarcamasiGuncelleyemez() {
        Kurum otherOrganization = new Kurum();
        otherOrganization.setId(9L);
        expense.getKampanya().setKurum(otherOrganization);
        when(harcamaRepository.harcamayiKilitliGetir(44L))
                .thenReturn(Optional.of(expense));

        assertThrows(AccessDeniedException.class, () ->
                harcamaService.gerceklesmisOlarakIsaretle(
                        44L, "0xmanager"));

        verify(kanitBelgesiRepository, never())
                .existsByHarcama_Id(anyLong());
    }
}
