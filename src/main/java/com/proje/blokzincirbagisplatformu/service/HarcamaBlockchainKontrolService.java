package com.proje.blokzincirbagisplatformu.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameterName;

import java.io.IOException;
import java.math.BigInteger;
import java.util.Map;

@Service
public class HarcamaBlockchainKontrolService {

    private static final BigInteger SEPOLIA_CHAIN_ID =
            BigInteger.valueOf(11155111L);
    private static final String ADDRESS_PATTERN = "0x[0-9a-fA-F]{40}";

    private final Web3j web3j;
    private final String contractAddress;

    public HarcamaBlockchainKontrolService(
            Web3j web3j,
            @Value("${blockchain.expense-contract-address:}")
            String contractAddress) {
        this.web3j = web3j;
        this.contractAddress = contractAddress;
    }

    public Map<String, Object> kontrolEt() throws IOException {
        if (contractAddress == null
                || !contractAddress.matches(ADDRESS_PATTERN)) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "A valid expense contract address is not configured.");
        }

        var chainResponse = web3j.ethChainId().send();
        if (chainResponse.hasError() || chainResponse.getChainId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to determine the blockchain network.");
        }
        BigInteger chainId = chainResponse.getChainId();
        if (!SEPOLIA_CHAIN_ID.equals(chainId)) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "The configured blockchain RPC is not connected to Sepolia.");
        }

        var codeResponse = web3j.ethGetCode(
                contractAddress,
                DefaultBlockParameterName.LATEST).send();
        if (codeResponse.hasError()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to read expense contract bytecode.");
        }

        String code = codeResponse.getCode();
        boolean deployed = code != null
                && !code.equalsIgnoreCase("0x")
                && !code.equalsIgnoreCase("0x0");
        return Map.of(
                "agId", chainId,
                "sozlesmeAdresi", contractAddress,
                "sozlesmeDagitilmis", deployed);
    }
}
