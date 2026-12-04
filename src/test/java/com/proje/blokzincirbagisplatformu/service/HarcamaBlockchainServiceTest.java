package com.proje.blokzincirbagisplatformu.service;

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
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.HarcamaRepository;
import com.proje.blokzincirbagisplatformu.repository.KanitBelgesiRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.web3j.abi.EventEncoder;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.methods.response.Log;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.utils.Numeric;

import java.math.BigInteger;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class HarcamaBlockchainServiceTest {

    private static final String CONTRACT =
            "0x1111111111111111111111111111111111111111";
    private static final String ADMIN =
            "0x2222222222222222222222222222222222222222";
    private static final String MANAGER =
            "0x3333333333333333333333333333333333333333";
    private static final String RECIPIENT =
            "0x4444444444444444444444444444444444444444";
    private static final String TX =
            "0x" + "a".repeat(64);
    private static final String BLOCK_HASH =
            "0x" + "b".repeat(64);
    private static final String EVIDENCE_HASH = "a".repeat(64);

    private HarcamaRepository expenseRepository;
    private KanitBelgesiRepository evidenceRepository;
    private CuzdanRepository walletRepository;
    private BlockchainIslemRepository operationRepository;
    private Web3j web3j;
    private HarcamaBlockchainService service;
    private Harcama expense;
    private Cuzdan adminWallet;
    private TransactionReceipt receipt;

    @BeforeEach
    void setUp() throws Exception {
        expenseRepository = mock(HarcamaRepository.class);
        evidenceRepository = mock(KanitBelgesiRepository.class);
        walletRepository = mock(CuzdanRepository.class);
        operationRepository = mock(BlockchainIslemRepository.class);
        web3j = mock(Web3j.class, RETURNS_DEEP_STUBS);
        service = new HarcamaBlockchainService(
                expenseRepository,
                evidenceRepository,
                walletRepository,
                operationRepository,
                web3j,
                CONTRACT);

        Kurum institution = new Kurum();
        institution.setId(33L);
        Kullanici manager = user(41L, KullaniciRol.KURUM_YONETICISI);
        manager.setKurum(institution);
        Cuzdan managerWallet = wallet(MANAGER, manager);
        when(walletRepository.findByCuzdanAdresiIgnoreCase(MANAGER))
                .thenReturn(Optional.of(managerWallet));

        Kullanici admin = user(42L, KullaniciRol.SISTEM_YONETICISI);
        adminWallet = wallet(ADMIN, admin);
        when(walletRepository.findByCuzdanAdresiIgnoreCase(ADMIN))
                .thenReturn(Optional.of(adminWallet));

        Tedarikci supplier = new Tedarikci();
        supplier.setCuzdanAdresi(RECIPIENT);
        Kampanya campaign = new Kampanya();
        campaign.setId(22L);
        campaign.setKurum(institution);
        expense = new Harcama();
        expense.setId(11L);
        expense.setDurum(HarcamaDurumu.ONAYLANDI);
        expense.setParaBirimi("ETH");
        expense.setTutar(new java.math.BigDecimal("0.25"));
        expense.setKampanya(campaign);
        expense.setTedarikci(supplier);
        when(expenseRepository.harcamayiKilitliGetir(11L))
                .thenReturn(Optional.of(expense));
        when(evidenceRepository.findFirstByHarcama_IdOrderByIdAsc(11L))
                .thenReturn(Optional.of(evidence()));

        receipt = receiptWithRecordedEvent();
        when(web3j.ethChainId().send().getChainId()).thenReturn(
                BigInteger.valueOf(HarcamaBlockchainService.SEPOLIA_CHAIN_ID));
        when(web3j.ethGetTransactionReceipt(TX).send()
                .getTransactionReceipt()).thenReturn(Optional.of(receipt));
    }

    @Test
    void matchingConfirmedExpenseReceiptIsRecordedAsPending() {
        when(operationRepository.findByHarcama_Id(11L)).thenReturn(List.of());
        when(operationRepository.findByTransactionHash(TX))
                .thenReturn(Optional.empty());
        when(operationRepository.save(any(BlockchainIslem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var saved = service.transactionDogrulaVeKaydet(11L, TX, ADMIN);

        assertEquals(11L, saved.harcamaId());
        assertEquals(TX, saved.transactionHash());
        assertEquals("BEKLEMEDE", saved.durum());
        verify(operationRepository).save(any(BlockchainIslem.class));
    }

    @Test
    void failedReceiptIsRejectedWithoutSavingAnOperation() {
        when(operationRepository.findByHarcama_Id(11L)).thenReturn(List.of());
        when(operationRepository.findByTransactionHash(TX))
                .thenReturn(Optional.empty());
        when(receipt.getStatus()).thenReturn("0x0");

        assertThrows(IllegalArgumentException.class, () ->
                service.transactionDogrulaVeKaydet(11L, TX, ADMIN));
        verify(operationRepository, never()).save(any());
    }

    @Test
    void nonAdministratorCannotRegisterOnChainApproval() {
        clearInvocations(web3j);
        Kullanici donor = user(55L, KullaniciRol.BAGISCI);
        Cuzdan donorWallet = wallet(ADMIN, donor);
        when(walletRepository.findByCuzdanAdresiIgnoreCase(ADMIN))
                .thenReturn(Optional.of(donorWallet));

        assertThrows(AccessDeniedException.class, () ->
                service.transactionDogrulaVeKaydet(11L, TX, ADMIN));
        verify(web3j, never()).ethGetTransactionReceipt(any());
        verify(operationRepository, never()).save(any());
    }

    @Test
    void sameTransactionCanBeSubmittedAgainButCannotDuplicateTheExpense() {
        BlockchainIslem existing = new BlockchainIslem();
        existing.setIslemTuru(BlockchainIslemTuru.HARCAMA);
        existing.setDurum(BlockchainIslemDurumu.BEKLEMEDE);
        existing.setTransactionHash(TX);
        existing.setHarcama(expense);
        when(operationRepository.findByHarcama_Id(11L))
                .thenReturn(List.of(existing));

        var response = service.transactionDogrulaVeKaydet(11L, TX, ADMIN);

        assertEquals(TX, response.transactionHash());
        verify(operationRepository, never()).save(any());
        assertThrows(IllegalArgumentException.class, () ->
                service.transactionDogrulaVeKaydet(
                        11L, "0x" + "c".repeat(64), ADMIN));
    }

    private TransactionReceipt receiptWithRecordedEvent() {
        TransactionReceipt result = mock(TransactionReceipt.class);
        when(result.getStatus()).thenReturn("0x1");
        when(result.getTransactionHash()).thenReturn(TX);
        when(result.getFrom()).thenReturn(ADMIN);
        when(result.getTo()).thenReturn(CONTRACT);
        when(result.getBlockNumber()).thenReturn(BigInteger.TEN);
        when(result.getBlockHash()).thenReturn(BLOCK_HASH);
        Log log = new Log();
        log.setAddress(CONTRACT);
        log.setTopics(List.of(
                EventEncoder.encode(
                        HarcamaBlockchainService.expenseRecordedEvent()),
                topic(BigInteger.valueOf(11)),
                topic(BigInteger.valueOf(22)),
                addressTopic(RECIPIENT)));
        log.setData(FunctionEncoder.encodeConstructor(List.of(
                new Uint256(BigInteger.valueOf(33)),
                new Uint256(new BigInteger("250000000000000000")),
                new Bytes32(Numeric.hexStringToByteArray(
                        "0x" + EVIDENCE_HASH)),
                new Address(MANAGER),
                new Address(ADMIN),
                new Uint256(BigInteger.valueOf(1000)))));
        log.setTransactionHash(TX);
        log.setBlockNumber("0xa");
        log.setBlockHash(BLOCK_HASH);
        log.setLogIndex("0x0");
        log.setRemoved(false);
        when(result.getLogs()).thenReturn(List.of(log));
        return result;
    }

    private String topic(BigInteger value) {
        return "0x" + String.format("%064x", value);
    }

    private String addressTopic(String address) {
        return "0x" + "0".repeat(24) + address.substring(2);
    }

    private KanitBelgesi evidence() {
        KanitBelgesi evidence = new KanitBelgesi();
        evidence.setDosyaHash(EVIDENCE_HASH);
        return evidence;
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
