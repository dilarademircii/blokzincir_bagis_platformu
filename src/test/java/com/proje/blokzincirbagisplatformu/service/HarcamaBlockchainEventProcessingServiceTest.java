package com.proje.blokzincirbagisplatformu.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proje.blokzincirbagisplatformu.model.BlockchainEvent;
import com.proje.blokzincirbagisplatformu.model.BlockchainIslem;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Harcama;
import com.proje.blokzincirbagisplatformu.model.Kampanya;
import com.proje.blokzincirbagisplatformu.model.KanitBelgesi;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.Kurum;
import com.proje.blokzincirbagisplatformu.model.Tedarikci;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemTuru;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HarcamaDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KanitBelgesiRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameter;
import org.web3j.protocol.core.methods.response.EthBlock;

import java.math.BigInteger;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class HarcamaBlockchainEventProcessingServiceTest {

    private static final String CONTRACT =
            "0x1111111111111111111111111111111111111111";
    private static final String ADMIN =
            "0x2222222222222222222222222222222222222222";
    private static final String MANAGER =
            "0x3333333333333333333333333333333333333333";
    private static final String RECIPIENT =
            "0x4444444444444444444444444444444444444444";
    private static final String TX = "0x" + "a".repeat(64);
    private static final String BLOCK_HASH = "0x" + "b".repeat(64);
    private static final String EVIDENCE_HASH = "a".repeat(64);

    private BlockchainEventRepository eventRepository;
    private BlockchainIslemRepository operationRepository;
    private CuzdanRepository walletRepository;
    private KanitBelgesiRepository evidenceRepository;
    private Web3j web3j;
    private EthBlock.Block canonicalBlock;
    private HarcamaBlockchainEventProcessingService processor;
    private BlockchainEvent event;
    private BlockchainIslem operation;

    @BeforeEach
    void setUp() throws Exception {
        eventRepository = mock(BlockchainEventRepository.class);
        operationRepository = mock(BlockchainIslemRepository.class);
        walletRepository = mock(CuzdanRepository.class);
        evidenceRepository = mock(KanitBelgesiRepository.class);
        web3j = mock(Web3j.class, RETURNS_DEEP_STUBS);
        processor = new HarcamaBlockchainEventProcessingService(
                eventRepository,
                operationRepository,
                walletRepository,
                evidenceRepository,
                web3j,
                new ObjectMapper(),
                CONTRACT,
                12);

        Kurum institution = new Kurum();
        institution.setId(33L);
        Kullanici manager = user(41L, KullaniciRol.KURUM_YONETICISI);
        manager.setKurum(institution);
        Kullanici admin = user(42L, KullaniciRol.SISTEM_YONETICISI);
        when(walletRepository.findByCuzdanAdresiIgnoreCase(MANAGER))
                .thenReturn(Optional.of(wallet(MANAGER, manager)));
        when(walletRepository.findByCuzdanAdresiIgnoreCase(ADMIN))
                .thenReturn(Optional.of(wallet(ADMIN, admin)));

        Tedarikci supplier = new Tedarikci();
        supplier.setCuzdanAdresi(RECIPIENT);
        Kampanya campaign = new Kampanya();
        campaign.setId(22L);
        campaign.setKurum(institution);
        Harcama expense = new Harcama();
        expense.setId(11L);
        expense.setDurum(HarcamaDurumu.ONAYLANDI);
        expense.setParaBirimi("ETH");
        expense.setTutar(new java.math.BigDecimal("0.25"));
        expense.setKampanya(campaign);
        expense.setTedarikci(supplier);

        operation = new BlockchainIslem();
        operation.setIslemTuru(BlockchainIslemTuru.HARCAMA);
        operation.setDurum(BlockchainIslemDurumu.BEKLEMEDE);
        operation.setChainId(HarcamaBlockchainService.SEPOLIA_CHAIN_ID);
        operation.setTransactionHash(TX);
        operation.setTutar(new java.math.BigDecimal("0.25"));
        operation.setGonderenAdres(ADMIN);
        operation.setAliciAdres(CONTRACT);
        operation.setBlokNumarasi(100L);
        operation.setBlokHash(BLOCK_HASH);
        operation.setHarcama(expense);

        event = new BlockchainEvent();
        event.setId(7L);
        event.setChainId(HarcamaBlockchainService.SEPOLIA_CHAIN_ID);
        event.setEventAdi("ExpenseRecorded");
        event.setTransactionHash(TX);
        event.setBlokNumarasi(100L);
        event.setBlockHash(BLOCK_HASH);
        event.setContractAddress(CONTRACT);
        event.setCanonical(true);
        event.setIslendi(false);
        event.setEventVerisi("""
                {"expenseId":"11","campaignId":"22","institutionId":"33","recipient":"%s",
                 "amountWei":"250000000000000000","evidenceHash":"0x%s",
                 "proposer":"%s","approver":"%s","recordedAt":"1000"}
                """.formatted(RECIPIENT, EVIDENCE_HASH, MANAGER, ADMIN));
        KanitBelgesi evidence = new KanitBelgesi();
        evidence.setDosyaHash(EVIDENCE_HASH);
        when(evidenceRepository.findFirstByHarcama_IdOrderByIdAsc(11L))
                .thenReturn(Optional.of(evidence));
        when(eventRepository.islenmemisEventiKilitle(7L))
                .thenReturn(Optional.of(event));
        when(operationRepository.findByTransactionHash(TX))
                .thenReturn(Optional.of(operation));
        when(web3j.ethChainId().send().getChainId()).thenReturn(
                BigInteger.valueOf(HarcamaBlockchainService.SEPOLIA_CHAIN_ID));
        canonicalBlock = mock(EthBlock.Block.class);
        when(canonicalBlock.getHash()).thenReturn(BLOCK_HASH);
        when(web3j.ethGetBlockByNumber(
                any(DefaultBlockParameter.class), eq(false))
                .send().getBlock()).thenReturn(canonicalBlock);
        when(operationRepository.save(any(BlockchainIslem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(eventRepository.save(any(BlockchainEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void eventRemainsPendingUntilRequiredConfirmations() throws Exception {
        when(web3j.ethBlockNumber().send().getBlockNumber())
                .thenReturn(BigInteger.valueOf(110));

        assertFalse(processor.process(7L));
        assertFalse(Boolean.TRUE.equals(event.getIslendi()));
        verify(operationRepository, never()).save(any());
    }

    @Test
    void confirmedCanonicalExpenseEventUpdatesOnlyItsMatchingOperation()
            throws Exception {
        when(web3j.ethBlockNumber().send().getBlockNumber())
                .thenReturn(BigInteger.valueOf(111));

        assertTrue(processor.process(7L));
        assertTrue(event.getIslendi());
        assertEquals(BlockchainIslemDurumu.ONAYLANDI, operation.getDurum());
        assertNotNull(operation.getOnaylanmaTarihi());
        verify(eventRepository).save(event);
        verify(operationRepository).save(operation);
    }

    @Test
    void eventWithNonCanonicalBlockHashRemainsUnprocessed() throws Exception {
        when(web3j.ethBlockNumber().send().getBlockNumber())
                .thenReturn(BigInteger.valueOf(111));
        when(canonicalBlock.getHash()).thenReturn("0x" + "c".repeat(64));

        assertFalse(processor.process(7L));
        assertFalse(Boolean.TRUE.equals(event.getIslendi()));
        verify(operationRepository, never()).save(any());
    }

    @Test
    void eventWithWrongContractIsRejected() {
        event.setContractAddress("0x" + "c".repeat(40));

        assertThrows(IllegalArgumentException.class,
                () -> processor.process(7L));
        verify(operationRepository, never()).save(any());
    }

    @Test
    void eventWithMismatchedCampaignOrAmountIsRejected() throws Exception {
        when(web3j.ethBlockNumber().send().getBlockNumber())
                .thenReturn(BigInteger.valueOf(111));
        event.setEventVerisi(event.getEventVerisi()
                .replace("\"campaignId\":\"22\"", "\"campaignId\":\"23\""));

        assertThrows(IllegalArgumentException.class,
                () -> processor.process(7L));
        verify(operationRepository, never()).save(any());

        event.setEventVerisi(event.getEventVerisi()
                .replace("\"campaignId\":\"23\"", "\"campaignId\":\"22\"")
                .replace(
                        "\"amountWei\":\"250000000000000000\"",
                        "\"amountWei\":\"250000000000000001\""));
        assertThrows(IllegalArgumentException.class,
                () -> processor.process(7L));
        verify(operationRepository, never()).save(any());
    }

    @Test
    void eventWithApproverDifferentFromRegisteredOperationSenderIsRejected()
            throws Exception {
        when(web3j.ethBlockNumber().send().getBlockNumber())
                .thenReturn(BigInteger.valueOf(111));
        event.setEventVerisi(event.getEventVerisi()
                .replace(ADMIN, "0x5555555555555555555555555555555555555555"));

        assertThrows(AccessDeniedException.class,
                () -> processor.process(7L));
        verify(operationRepository, never()).save(any());
    }

    private Kullanici user(Long id, KullaniciRol role) {
        Kullanici user = new Kullanici();
        user.setId(id);
        user.setRol(role);
        user.setHesapDurumu(HesapDurumu.AKTIF);
        return user;
    }

    private Cuzdan wallet(String address, Kullanici user) {
        Cuzdan wallet = new Cuzdan();
        wallet.setCuzdanAdresi(address);
        wallet.setDurum(CuzdanDurumu.DOGRULANDI);
        wallet.setKullanici(user);
        return wallet;
    }
}
