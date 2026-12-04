package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.model.Bagis;
import com.proje.blokzincirbagisplatformu.model.BlockchainIslem;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.BagisDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemDurumu;
import com.proje.blokzincirbagisplatformu.repository.BagisRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.methods.response.TransactionReceipt;

import java.math.BigInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class BlockchainBagisOnaylayiciTest {

    private BlockchainIslemRepository blockchainIslemRepository;
    private BagisRepository bagisRepository;
    private BildirimService bildirimService;
    private DenetimKaydiService denetimKaydiService;
    private BlockchainBagisOnaylayici onaylayici;

    @BeforeEach
    void setUp() {
        blockchainIslemRepository = mock(BlockchainIslemRepository.class);
        bagisRepository = mock(BagisRepository.class);
        bildirimService = mock(BildirimService.class);
        denetimKaydiService = mock(DenetimKaydiService.class);
        onaylayici = new BlockchainBagisOnaylayici(
                blockchainIslemRepository,
                bagisRepository,
                bildirimService,
                denetimKaydiService,
                mock(Web3j.class),
                12
        );
    }

    @Test
    void onBirOnaydaBagisBeklemedeKalir() {
        BlockchainIslem islem = bekleyenIslem();

        onaylayici.onayDurumunuUygula(
                islem,
                BigInteger.valueOf(110),
                makbuz(BigInteger.valueOf(100), "0xblock"),
                "0xblock"
        );

        assertEquals(BlockchainIslemDurumu.BEKLEMEDE, islem.getDurum());
        assertEquals(BagisDurumu.BEKLEMEDE, islem.getBagis().getDurum());
        verify(blockchainIslemRepository).save(islem);
        verifyNoInteractions(bagisRepository, bildirimService);
    }

    @Test
    void onIkiOnaydaBagisBasariliOlur() {
        BlockchainIslem islem = bekleyenIslem();

        onaylayici.onayDurumunuUygula(
                islem,
                BigInteger.valueOf(111),
                makbuz(BigInteger.valueOf(100), "0xblock"),
                "0xblock"
        );

        assertEquals(BlockchainIslemDurumu.ONAYLANDI, islem.getDurum());
        assertEquals(BagisDurumu.BASARILI, islem.getBagis().getDurum());
        assertEquals("0xblock", islem.getBlokHash());
        assertEquals(100L, islem.getBlokNumarasi());
        verify(blockchainIslemRepository).save(islem);
        verify(bagisRepository).save(islem.getBagis());
        verify(bildirimService).bildirimOlusturBirKez(
                7L,
                "Bağışınız Başarıyla Doğrulandı",
                "Bağışınız Sepolia blockchain ağı üzerinde başarıyla onaylandı.",
                com.proje.blokzincirbagisplatformu.model.enums.BildirimTuru.BAGIS,
                "BAGIS_BASARILI:7"
        );
    }

    @Test
    void canonicalBlokDegismisseOnayliBagisBasariliKalir() {
        BlockchainIslem islem = bekleyenIslem();
        islem.setDurum(BlockchainIslemDurumu.ONAYLANDI);
        islem.setBlokHash("0xorphaned");
        islem.getBagis().setDurum(BagisDurumu.BASARILI);

        onaylayici.onayDurumunuUygula(
                islem,
                BigInteger.valueOf(111),
                makbuz(BigInteger.valueOf(100), "0xcanonical"),
                "0xcanonical"
        );

        assertEquals(BlockchainIslemDurumu.BASARISIZ, islem.getDurum());
        assertEquals(BagisDurumu.BASARILI, islem.getBagis().getDurum());
        verify(blockchainIslemRepository).save(islem);
        verifyNoInteractions(bagisRepository, bildirimService);
        verify(denetimKaydiService).kayitOlusturBirKez(
                isNull(),
                eq("BLOCKCHAIN_BAGIS_BASARISIZ"),
                eq("Bagis"),
                eq(7L),
                isNull(),
                eq("Transaction bloğu canonical değil."),
                isNull(),
                eq("BLOCKCHAIN_BAGIS_BASARISIZ:7")
        );
    }

    @Test
    void failedTransactionMarksPendingDonationFailed() {
        BlockchainIslem islem = bekleyenIslem();

        onaylayici.onayDurumunuUygula(
                islem,
                BigInteger.valueOf(111),
                basarisizMakbuz(),
                "0xblock"
        );

        assertEquals(BlockchainIslemDurumu.BASARISIZ, islem.getDurum());
        assertEquals(BagisDurumu.BASARISIZ, islem.getBagis().getDurum());
        verify(blockchainIslemRepository).save(islem);
        verify(bagisRepository).save(islem.getBagis());
        verify(bildirimService).bildirimOlusturBirKez(
                7L,
                "Bağış doğrulanamadı",
                "Bağış işleminiz blockchain üzerinde doğrulanamadı.",
                com.proje.blokzincirbagisplatformu.model.enums.BildirimTuru.BAGIS,
                "BAGIS_BASARISIZ:7"
        );
    }

    private BlockchainIslem bekleyenIslem() {
        Kullanici bagisci = new Kullanici();
        bagisci.setId(7L);

        Bagis bagis = new Bagis();
        bagis.setId(7L);
        bagis.setBagisci(bagisci);
        bagis.setDurum(BagisDurumu.BEKLEMEDE);

        BlockchainIslem islem = new BlockchainIslem();
        islem.setDurum(BlockchainIslemDurumu.BEKLEMEDE);
        islem.setBagis(bagis);
        return islem;
    }

    private TransactionReceipt makbuz(BigInteger blockNumber, String blockHash) {
        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.getStatus()).thenReturn("0x1");
        when(receipt.getBlockNumber()).thenReturn(blockNumber);
        when(receipt.getBlockHash()).thenReturn(blockHash);
        return receipt;
    }

    private TransactionReceipt basarisizMakbuz() {
        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.getStatus()).thenReturn("0x0");
        return receipt;
    }
}
