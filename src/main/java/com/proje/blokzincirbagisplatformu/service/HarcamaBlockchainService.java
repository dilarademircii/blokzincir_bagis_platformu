
package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.dto.response.HarcamaBlockchainCallResponse;
import com.proje.blokzincirbagisplatformu.dto.response.HarcamaBlockchainResponse;
import com.proje.blokzincirbagisplatformu.model.BlockchainIslem;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Harcama;
import com.proje.blokzincirbagisplatformu.model.KanitBelgesi;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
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

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.web3j.abi.EventEncoder;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.FunctionReturnDecoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Event;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.methods.response.Log;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.utils.Numeric;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class HarcamaBlockchainService {

    public static final long SEPOLIA_CHAIN_ID = 11155111L;

    private static final BigDecimal WEI_PER_ETH =
            new BigDecimal("1000000000000000000");

    private static final Event EXPENSE_RECORDED = new Event(
            "ExpenseRecorded",
            Arrays.asList(
                    new TypeReference<Uint256>(true) {},
                    new TypeReference<Uint256>(true) {},
                    new TypeReference<Address>(true) {},
                    new TypeReference<Uint256>() {},
                    new TypeReference<Uint256>() {},
                    new TypeReference<Bytes32>() {},
                    new TypeReference<Address>() {},
                    new TypeReference<Address>() {},
                    new TypeReference<Uint256>() {}
            ));

    private static final Event EXPENSE_CANCELLED = new Event(
            "ExpenseCancelled",
            Arrays.asList(
                    new TypeReference<Uint256>(true) {},
                    new TypeReference<Uint256>(true) {},
                    new TypeReference<Uint256>(true) {},
                    new TypeReference<Address>() {},
                    new TypeReference<Address>() {},
                    new TypeReference<Uint256>() {}
            ));

    private final HarcamaRepository harcamaRepository;
    private final KanitBelgesiRepository kanitBelgesiRepository;
    private final CuzdanRepository cuzdanRepository;
    private final BlockchainIslemRepository blockchainIslemRepository;
    private final Web3j web3j;
    private final String contractAddress;

    public HarcamaBlockchainService(
            HarcamaRepository harcamaRepository,
            KanitBelgesiRepository kanitBelgesiRepository,
            CuzdanRepository cuzdanRepository,
            BlockchainIslemRepository blockchainIslemRepository,
            Web3j web3j,
            @Value("${blockchain.expense-contract-address:}")
            String contractAddress) {

        this.harcamaRepository = harcamaRepository;
        this.kanitBelgesiRepository = kanitBelgesiRepository;
        this.cuzdanRepository = cuzdanRepository;
        this.blockchainIslemRepository = blockchainIslemRepository;
        this.web3j = web3j;
        this.contractAddress = contractAddress;
    }

    @Transactional(readOnly = true)
    public HarcamaBlockchainCallResponse proposeCall(
            Long harcamaId,
            String walletAddress) {

        requireConfiguredContract();

        Cuzdan wallet = verifiedWallet(walletAddress);
        Kullanici user = wallet.getKullanici();

        if (user.getRol() != KullaniciRol.KURUM_YONETICISI
                || user.getKurum() == null) {
            throw new AccessDeniedException(
                    "Only an active institution manager can propose an expense.");
        }

        Harcama expense = harcamaRepository.findById(harcamaId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Expense not found."));

        validateApprovedExpense(expense);

        if (expense.getKampanya().getKurum() == null
                || !user.getKurum().getId().equals(
                expense.getKampanya().getKurum().getId())) {
            throw new AccessDeniedException(
                    "Expense does not belong to the caller's institution.");
        }

        BigInteger amountWei = amountToWei(expense);
        String recipient = recipientAddress(expense.getTedarikci());
        String evidenceHash = evidenceHash(harcamaId);

        Function function = new Function(
                "proposeExpense",
                List.of(
                        new Uint256(BigInteger.valueOf(expense.getId())),
                        new Uint256(BigInteger.valueOf(
                                expense.getKampanya().getKurum().getId())),
                        new Uint256(BigInteger.valueOf(
                                expense.getKampanya().getId())),
                        new Uint256(amountWei),
                        new Address(recipient),
                        new Bytes32(Numeric.hexStringToByteArray(evidenceHash))
                ),
                List.of());

        return new HarcamaBlockchainCallResponse(
                contractAddress,
                SEPOLIA_CHAIN_ID,
                "proposeExpense",
                FunctionEncoder.encode(function),
                "0",
                evidenceHash);
    }

    @Transactional(readOnly = true)
    public HarcamaBlockchainCallResponse approvalCall(
            Long harcamaId,
            String walletAddress) {

        requireConfiguredContract();

        Cuzdan wallet = verifiedWallet(walletAddress);

        if (wallet.getKullanici().getRol()
                != KullaniciRol.SISTEM_YONETICISI) {
            throw new AccessDeniedException(
                    "Only a system administrator can approve an expense on-chain.");
        }

        Harcama expense = harcamaRepository.findById(harcamaId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Expense not found."));

        validateApprovedExpense(expense);

        Function function = new Function(
                "approveExpense",
                List.of(new Uint256(BigInteger.valueOf(harcamaId))),
                List.of());

        return new HarcamaBlockchainCallResponse(
                contractAddress,
                SEPOLIA_CHAIN_ID,
                "approveExpense",
                FunctionEncoder.encode(function),
                "0",
                evidenceHash(harcamaId));
    }

    @Transactional(readOnly = true)
    public HarcamaBlockchainCallResponse cancelCall(
            Long harcamaId,
            String walletAddress) {

        requireConfiguredContract();

        Cuzdan wallet = verifiedWallet(walletAddress);
        Kullanici user = wallet.getKullanici();

        if (user.getRol() != KullaniciRol.KURUM_YONETICISI
                || user.getKurum() == null) {
            throw new AccessDeniedException(
                    "Only an institution manager can cancel an expense.");
        }

        Harcama expense = harcamaRepository.findById(harcamaId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Expense not found."));

        validateApprovedExpense(expense);

        if (!user.getKurum().getId().equals(
                expense.getKampanya().getKurum().getId())) {
            throw new AccessDeniedException(
                    "Expense does not belong to the caller's institution.");
        }

        boolean alreadyRecorded = blockchainIslemRepository
                .existsByHarcama_IdAndIslemTuru(
                        harcamaId,
                        BlockchainIslemTuru.HARCAMA);

        if (alreadyRecorded) {
            throw new IllegalStateException(
                    "An on-chain recorded expense cannot be cancelled.");
        }

        Function function = new Function(
                "cancelExpense",
                List.of(new Uint256(BigInteger.valueOf(harcamaId))),
                List.of());

        return new HarcamaBlockchainCallResponse(
                contractAddress,
                SEPOLIA_CHAIN_ID,
                "cancelExpense",
                FunctionEncoder.encode(function),
                "0",
                evidenceHash(harcamaId));
    }

    @Transactional
    public HarcamaBlockchainResponse transactionDogrulaVeKaydet(
            Long harcamaId,
            String transactionHash,
            String callerAddress) {

        requireConfiguredContract();

        Cuzdan callerWallet = verifiedWallet(callerAddress);
        Kullanici caller = callerWallet.getKullanici();

        if (caller.getRol() != KullaniciRol.SISTEM_YONETICISI) {
            throw new AccessDeniedException(
                    "Only a system administrator may register the on-chain approval.");
        }

        String normalizedHash = normalizeTransactionHash(transactionHash);

        Harcama expense = harcamaRepository.harcamayiKilitliGetir(harcamaId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Expense not found."));

        validateApprovedExpense(expense);

        BlockchainIslem existingForExpense = blockchainIslemRepository
                .findByHarcama_Id(harcamaId)
                .stream()
                .filter(operation ->
                        operation.getIslemTuru() == BlockchainIslemTuru.HARCAMA)
                .findFirst()
                .orElse(null);

        if (existingForExpense != null) {
            if (normalizedHash.equalsIgnoreCase(
                    existingForExpense.getTransactionHash())) {
                return toResponse(existingForExpense);
            }

            throw new IllegalArgumentException(
                    "An on-chain transaction is already associated with this expense.");
        }

        BlockchainIslem existingForHash = blockchainIslemRepository
                .findByTransactionHash(normalizedHash)
                .orElse(null);

        if (existingForHash != null) {
            throw new IllegalArgumentException(
                    "This transaction hash is already associated with another record.");
        }

        TransactionReceipt receipt = receiptGetir(normalizedHash);

        if (receipt.getTransactionHash() == null
                || !normalizedHash.equalsIgnoreCase(
                receipt.getTransactionHash())) {
            throw new IllegalArgumentException(
                    "RPC receipt does not match the requested transaction hash.");
        }

        ExpenseRecordedData event = matchingRecordedEvent(
                receipt,
                expense,
                callerWallet.getCuzdanAdresi());

        BlockchainIslem operation = new BlockchainIslem();
        operation.setIslemTuru(BlockchainIslemTuru.HARCAMA);
        operation.setDurum(BlockchainIslemDurumu.BEKLEMEDE);
        operation.setTransactionHash(normalizedHash);
        operation.setChainId(SEPOLIA_CHAIN_ID);
        operation.setTutar(expense.getTutar());
        operation.setGonderenAdres(event.approver());
        operation.setAliciAdres(contractAddress);
        operation.setHarcama(expense);
        operation.setBlokNumarasi(receipt.getBlockNumber().longValueExact());
        operation.setBlokHash(receipt.getBlockHash());

        BlockchainIslem saved = blockchainIslemRepository.save(operation);

        return toResponse(saved);
    }

    public ExpenseRecordedData matchingRecordedEvent(
            TransactionReceipt receipt,
            Harcama expense,
            String expectedApprover) {

        if (receipt == null
                || !"0x1".equalsIgnoreCase(receipt.getStatus())) {
            throw new IllegalArgumentException(
                    "Expense approval transaction receipt is missing or failed.");
        }

        if (receipt.getBlockNumber() == null
                || receipt.getBlockHash() == null
                || receipt.getBlockHash().isBlank()) {
            throw new IllegalArgumentException(
                    "Expense approval receipt has no canonical block details.");
        }

        try {
            BigInteger chainId = web3j.ethChainId().send().getChainId();

            if (!BigInteger.valueOf(SEPOLIA_CHAIN_ID).equals(chainId)) {
                throw new IllegalStateException(
                        "Blockchain RPC is not connected to Sepolia.");
            }
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not verify Sepolia chain ID.", exception);
        }

        if (receipt.getTo() == null
                || !contractAddress.equalsIgnoreCase(receipt.getTo())) {
            throw new IllegalArgumentException(
                    "Transaction target is not the configured expense contract.");
        }

        if (receipt.getFrom() == null
                || !expectedApprover.equalsIgnoreCase(receipt.getFrom())) {
            throw new AccessDeniedException(
                    "Transaction sender does not match the authenticated approver wallet.");
        }

        if (receipt.getLogs() == null) {
            throw new IllegalArgumentException(
                    "Expense approval receipt contains no logs.");
        }

        List<ExpenseRecordedData> matches = receipt.getLogs().stream()
                .filter(log -> log.getTransactionHash() != null
                        && log.getTransactionHash().equalsIgnoreCase(
                        receipt.getTransactionHash()))
                .filter(log -> log.getBlockNumber() != null
                        && log.getBlockNumber().equals(receipt.getBlockNumber()))
                .filter(log -> log.getBlockHash() != null
                        && log.getBlockHash().equalsIgnoreCase(
                        receipt.getBlockHash()))
                .filter(log -> !log.isRemoved())
                .filter(log -> contractAddress.equalsIgnoreCase(log.getAddress()))
                .filter(log -> log.getTopics() != null
                        && log.getTopics().size() == 4
                        && EventEncoder.encode(EXPENSE_RECORDED)
                        .equalsIgnoreCase(log.getTopics().get(0)))
                .map(this::decodeRecordedEvent)
                .filter(data -> eventMatchesExpense(data, expense))
                .toList();

        if (matches.size() != 1) {
            throw new IllegalArgumentException(
                    "Receipt must contain exactly one ExpenseRecorded event matching this expense.");
        }

        ExpenseRecordedData data = matches.get(0);

        if (data.recordedAt() == null
                || data.recordedAt().signum() <= 0
                || data.approver() == null
                || !data.approver().equalsIgnoreCase(expectedApprover)
                || data.proposer().equalsIgnoreCase(data.approver())) {
            throw new AccessDeniedException(
                    "Expense approval event has an invalid or self-approving signer.");
        }

        verifyInstitutionProposer(data.proposer(), expense);

        return data;
    }

    public ExpenseCancelledData matchingCancelledEvent(
            TransactionReceipt receipt,
            Harcama expense,
            String expectedCanceller) {

        if (receipt == null
                || !"0x1".equalsIgnoreCase(receipt.getStatus())) {
            throw new IllegalArgumentException(
                    "Expense cancellation transaction receipt is missing or failed.");
        }

        if (receipt.getBlockNumber() == null
                || receipt.getBlockHash() == null
                || receipt.getBlockHash().isBlank()) {
            throw new IllegalArgumentException(
                    "Expense cancellation receipt has no canonical block details.");
        }

        try {
            BigInteger chainId = web3j.ethChainId().send().getChainId();

            if (!BigInteger.valueOf(SEPOLIA_CHAIN_ID).equals(chainId)) {
                throw new IllegalStateException(
                        "Blockchain RPC is not connected to Sepolia.");
            }
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not verify Sepolia chain ID.", exception);
        }

        if (receipt.getTo() == null
                || !contractAddress.equalsIgnoreCase(receipt.getTo())) {
            throw new IllegalArgumentException(
                    "Transaction target is not the configured expense contract.");
        }

        if (receipt.getFrom() == null
                || !expectedCanceller.equalsIgnoreCase(receipt.getFrom())) {
            throw new AccessDeniedException(
                    "Transaction sender does not match the authenticated canceller wallet.");
        }

        if (receipt.getLogs() == null) {
            throw new IllegalArgumentException(
                    "Expense cancellation receipt contains no logs.");
        }

        List<ExpenseCancelledData> matches = receipt.getLogs().stream()
                .filter(log -> log.getTransactionHash() != null
                        && log.getTransactionHash().equalsIgnoreCase(
                        receipt.getTransactionHash()))
                .filter(log -> log.getBlockNumber() != null
                        && log.getBlockNumber().equals(receipt.getBlockNumber()))
                .filter(log -> log.getBlockHash() != null
                        && log.getBlockHash().equalsIgnoreCase(
                        receipt.getBlockHash()))
                .filter(log -> !log.isRemoved())
                .filter(log -> log.getAddress() != null
                        && contractAddress.equalsIgnoreCase(log.getAddress()))
                .filter(log -> log.getTopics() != null
                        && log.getTopics().size() == 4
                        && EventEncoder.encode(EXPENSE_CANCELLED)
                        .equalsIgnoreCase(log.getTopics().get(0)))
                .map(this::decodeCancelledEvent)
                .filter(data -> data.expenseId().equals(
                        BigInteger.valueOf(expense.getId())))
                .filter(data -> data.institutionId().equals(
                        BigInteger.valueOf(
                                expense.getKampanya().getKurum().getId())))
                .filter(data -> data.campaignId().equals(
                        BigInteger.valueOf(expense.getKampanya().getId())))
                .filter(data -> data.cancelledBy() != null
                        && data.cancelledBy().equalsIgnoreCase(expectedCanceller))
                .toList();

        if (matches.size() != 1) {
            throw new IllegalArgumentException(
                    "Receipt must contain exactly one ExpenseCancelled event matching this expense.");
        }

        ExpenseCancelledData data = matches.get(0);

        if (data.cancelledAt() == null
                || data.cancelledAt().signum() <= 0
                || data.proposer() == null
                || data.cancelledBy() == null) {
            throw new IllegalArgumentException(
                    "Expense cancellation event contains invalid data.");
        }

        verifyInstitutionProposer(data.proposer(), expense);
        verifyInstitutionCanceller(data.cancelledBy(), expense);

        return data;
    }

    private void verifyInstitutionProposer(
            String proposer,
            Harcama expense) {

        Cuzdan proposerWallet = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(proposer)
                .orElseThrow(() -> new AccessDeniedException(
                        "Expense proposer wallet is not registered."));

        Kullanici proposerUser = proposerWallet.getKullanici();

        if (proposerWallet.getDurum() != CuzdanDurumu.DOGRULANDI
                || proposerUser == null
                || proposerUser.getHesapDurumu() != HesapDurumu.AKTIF
                || proposerUser.getRol() != KullaniciRol.KURUM_YONETICISI
                || proposerUser.getKurum() == null
                || !proposerUser.getKurum().getId().equals(
                expense.getKampanya().getKurum().getId())) {
            throw new AccessDeniedException(
                    "Expense proposal was not submitted by an active manager of its institution.");
        }
    }

    private void verifyInstitutionCanceller(
            String canceller,
            Harcama expense) {

        Cuzdan cancellerWallet = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(canceller)
                .orElseThrow(() -> new AccessDeniedException(
                        "Expense canceller wallet is not registered."));

        Kullanici cancellerUser = cancellerWallet.getKullanici();

        if (cancellerWallet.getDurum() != CuzdanDurumu.DOGRULANDI
                || cancellerUser == null
                || cancellerUser.getHesapDurumu() != HesapDurumu.AKTIF
                || cancellerUser.getRol() != KullaniciRol.KURUM_YONETICISI
                || cancellerUser.getKurum() == null
                || !cancellerUser.getKurum().getId().equals(
                expense.getKampanya().getKurum().getId())) {
            throw new AccessDeniedException(
                    "Expense cancellation was not performed by an active manager of its institution.");
        }
    }

    private boolean eventMatchesExpense(
            ExpenseRecordedData event,
            Harcama expense) {

        return event.expenseId().equals(BigInteger.valueOf(expense.getId()))
                && event.campaignId().equals(BigInteger.valueOf(
                expense.getKampanya().getId()))
                && event.institutionId().equals(BigInteger.valueOf(
                expense.getKampanya().getKurum().getId()))
                && event.amountWei().equals(amountToWei(expense))
                && event.recipient().equalsIgnoreCase(
                recipientAddress(expense.getTedarikci()))
                && event.evidenceHash().equalsIgnoreCase(
                evidenceHash(expense.getId()));
    }

    public ExpenseRecordedData decodeRecordedEvent(Log log) {

        if (log.getTopics().size() != 4) {
            throw new IllegalArgumentException(
                    "ExpenseRecorded event has invalid indexed fields.");
        }

        List<Type> values = FunctionReturnDecoder.decode(
                log.getData(),
                EXPENSE_RECORDED.getNonIndexedParameters());

        if (values.size() != 6) {
            throw new IllegalArgumentException(
                    "ExpenseRecorded event data is malformed.");
        }

        return new ExpenseRecordedData(
                Numeric.toBigInt(log.getTopics().get(1)),
                Numeric.toBigInt(log.getTopics().get(2)),
                ((Uint256) values.get(0)).getValue(),
                "0x" + log.getTopics().get(3).substring(26),
                ((Uint256) values.get(1)).getValue(),
                Numeric.toHexString(((Bytes32) values.get(2)).getValue()),
                ((Address) values.get(3)).getValue(),
                ((Address) values.get(4)).getValue(),
                ((Uint256) values.get(5)).getValue());
    }

    public ExpenseCancelledData decodeCancelledEvent(Log log) {

        if (log == null
                || log.getTopics() == null
                || log.getTopics().size() != 4) {
            throw new IllegalArgumentException(
                    "ExpenseCancelled event has invalid indexed fields.");
        }

        List<Type> values = FunctionReturnDecoder.decode(
                log.getData(),
                EXPENSE_CANCELLED.getNonIndexedParameters());

        if (values.size() != 3) {
            throw new IllegalArgumentException(
                    "ExpenseCancelled event data is malformed.");
        }

        return new ExpenseCancelledData(
                Numeric.toBigInt(log.getTopics().get(1)),
                Numeric.toBigInt(log.getTopics().get(2)),
                Numeric.toBigInt(log.getTopics().get(3)),
                ((Address) values.get(0)).getValue(),
                ((Address) values.get(1)).getValue(),
                ((Uint256) values.get(2)).getValue());
    }

    private TransactionReceipt receiptGetir(String transactionHash) {

        try {
            Optional<TransactionReceipt> receipt = web3j
                    .ethGetTransactionReceipt(transactionHash)
                    .send()
                    .getTransactionReceipt();

            return receipt.orElseThrow(() -> new IllegalArgumentException(
                    "Expense approval transaction receipt is not available yet."));

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not retrieve expense approval transaction receipt.",
                    exception);
        }
    }

    private Cuzdan verifiedWallet(String address) {

        if (address == null || !address.matches("0x[0-9a-fA-F]{40}")) {
            throw new AccessDeniedException(
                    "Authenticated wallet is invalid.");
        }

        Cuzdan wallet = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(address)
                .orElseThrow(() -> new AccessDeniedException(
                        "Authenticated wallet is not registered."));

        Kullanici user = wallet.getKullanici();

        if (wallet.getDurum() != CuzdanDurumu.DOGRULANDI
                || user == null
                || user.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new AccessDeniedException(
                    "An active user with a verified wallet is required.");
        }

        return wallet;
    }

    private void validateApprovedExpense(Harcama expense) {

        if (expense.getDurum() != HarcamaDurumu.ONAYLANDI) {
            throw new IllegalArgumentException(
                    "Only an approved expense can be recorded on-chain.");
        }

        if (expense.getId() == null
                || expense.getKampanya() == null
                || expense.getKampanya().getId() == null
                || expense.getKampanya().getKurum() == null
                || expense.getKampanya().getKurum().getId() == null) {
            throw new IllegalArgumentException(
                    "Expense is missing its institution or campaign relation.");
        }

        if (!"ETH".equalsIgnoreCase(expense.getParaBirimi())) {
            throw new IllegalArgumentException(
                    "On-chain expense recording currently supports ETH-denominated amounts only.");
        }
    }

    public static BigInteger amountToWei(Harcama expense) {

        if (expense.getTutar() == null
                || expense.getTutar().signum() <= 0) {
            throw new IllegalArgumentException(
                    "Expense amount must be positive.");
        }

        try {
            return expense.getTutar()
                    .multiply(WEI_PER_ETH)
                    .toBigIntegerExact();

        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException(
                    "Expense amount has precision smaller than one wei.",
                    exception);
        }
    }

    private String recipientAddress(Tedarikci supplier) {

        String address = supplier == null
                ? null
                : supplier.getCuzdanAdresi();

        if (address == null
                || !address.matches("0x[0-9a-fA-F]{40}")
                || address.equalsIgnoreCase(
                "0x0000000000000000000000000000000000000000")) {
            throw new IllegalArgumentException(
                    "The expense supplier must have a valid wallet address.");
        }

        return address;
    }

    private String evidenceHash(Long expenseId) {

        KanitBelgesi evidence = kanitBelgesiRepository
                .findFirstByHarcama_IdOrderByIdAsc(expenseId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "At least one evidence document is required."));

        String hash = evidence.getDosyaHash();

        if (hash == null || !hash.matches("[0-9a-fA-F]{64}")) {
            throw new IllegalArgumentException(
                    "Expense evidence has an invalid SHA-256 hash.");
        }

        return "0x" + hash.toLowerCase();
    }

    private String normalizeTransactionHash(String hash) {

        if (hash == null || !hash.matches("0x[0-9a-fA-F]{64}")) {
            throw new IllegalArgumentException(
                    "Transaction hash must be a 32-byte hexadecimal value.");
        }

        return hash.toLowerCase();
    }

    private void requireConfiguredContract() {

        if (contractAddress == null
                || !contractAddress.matches("0x[0-9a-fA-F]{40}")
                || contractAddress.equalsIgnoreCase(
                "0x0000000000000000000000000000000000000000")) {
            throw new IllegalStateException(
                    "BLOCKCHAIN_EXPENSE_CONTRACT_ADDRESS must be configured after the new contract is deployed.");
        }
    }

    private HarcamaBlockchainResponse toResponse(
            BlockchainIslem operation) {

        return new HarcamaBlockchainResponse(
                operation.getHarcama().getId(),
                operation.getTransactionHash(),
                operation.getDurum().name(),
                operation.getBlokNumarasi(),
                operation.getBlokHash());
    }

    public static Event expenseRecordedEvent() {
        return EXPENSE_RECORDED;
    }

    public static Event expenseCancelledEvent() {
        return EXPENSE_CANCELLED;
    }

    public static Map<String, String> eventData(
            ExpenseRecordedData data) {

        Map<String, String> result = new LinkedHashMap<>();

        result.put("expenseId", data.expenseId().toString());
        result.put("campaignId", data.campaignId().toString());
        result.put("institutionId", data.institutionId().toString());
        result.put("recipient", data.recipient());
        result.put("amountWei", data.amountWei().toString());
        result.put("evidenceHash", data.evidenceHash());
        result.put("proposer", data.proposer());
        result.put("approver", data.approver());
        result.put("recordedAt", data.recordedAt().toString());

        return result;
    }

    public static Map<String, String> cancelledEventData(
            ExpenseCancelledData data) {

        Map<String, String> result = new LinkedHashMap<>();

        result.put("expenseId", data.expenseId().toString());
        result.put("institutionId", data.institutionId().toString());
        result.put("campaignId", data.campaignId().toString());
        result.put("proposer", data.proposer());
        result.put("cancelledBy", data.cancelledBy());
        result.put("cancelledAt", data.cancelledAt().toString());

        return result;
    }

    public record ExpenseRecordedData(
            BigInteger expenseId,
            BigInteger campaignId,
            BigInteger institutionId,
            String recipient,
            BigInteger amountWei,
            String evidenceHash,
            String proposer,
            String approver,
            BigInteger recordedAt) {
    }

    public record ExpenseCancelledData(
            BigInteger expenseId,
            BigInteger institutionId,
            BigInteger campaignId,
            String proposer,
            String cancelledBy,
            BigInteger cancelledAt) {
    }
}
