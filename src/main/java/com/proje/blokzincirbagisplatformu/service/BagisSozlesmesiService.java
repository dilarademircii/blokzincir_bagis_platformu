
package com.proje.blokzincirbagisplatformu.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.response.EthGetCode;
import org.web3j.protocol.core.methods.response.EthCall;
import org.web3j.protocol.core.methods.request.Transaction;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.FunctionReturnDecoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.generated.Uint256;

import java.io.IOException;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@Service
public class BagisSozlesmesiService {

    private static final String ADDRESS_PATTERN = "0x[0-9a-fA-F]{40}";

    @Autowired
    private Web3j web3j;

    @Value("${blockchain.contract-address:}")
    private String contractAddress;

    // Ethereum ağının ID değerini getirir
    public BigInteger agIdGetir() throws IOException {
        var response = web3j.ethChainId().send();
        if (response.hasError() || response.getChainId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Blockchain ağ kimliği okunamadı."
            );
        }
        return response.getChainId();
    }

    // Sözleşmenin dağıtılıp dağıtılmadığını kontrol eder
    public boolean sozlesmeDagitilmisMi() throws IOException {
        requireValidContractAddress();

        EthGetCode response = web3j.ethGetCode(
                contractAddress,
                DefaultBlockParameterName.LATEST
        ).send();
        if (response.hasError()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Sözleşme kodu RPC üzerinden okunamadı."
            );
        }

        String kod = response.getCode();

        return kod != null
                && !kod.equals("0x")
                && !kod.equals("0x0");
    }

    // Akıllı sözleşmenin toplam ETH bakiyesini Wei olarak getirir
    public BigInteger toplamBakiyeGetir() throws IOException {
        requireValidContractAddress();

        Function function = new Function(
                "toplamBakiye",
                Collections.emptyList(),
                Arrays.asList(new TypeReference<Uint256>() {})
        );

        String encodedFunction = FunctionEncoder.encode(function);

        EthCall response = web3j.ethCall(
                Transaction.createEthCallTransaction(
                        null,
                        contractAddress,
                        encodedFunction
                ),
                DefaultBlockParameterName.LATEST
        ).send();
        if (response.hasError()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Sözleşme bakiyesi RPC üzerinden okunamadı."
            );
        }

        List<org.web3j.abi.datatypes.Type> sonuc =
                FunctionReturnDecoder.decode(
                        response.getValue(),
                        function.getOutputParameters()
                );

        if (sonuc.isEmpty()) {
            throw new IllegalStateException("Sözleşmeden bakiye bilgisi alınamadı.");
        }

        return (BigInteger) sonuc.get(0).getValue();
    }

    public String getContractAddress() {
        return contractAddress;
    }

    // Kampanyaya yapılan toplam bağış miktarını Wei olarak getirir
    public BigInteger kampanyaToplamBagisGetir(BigInteger kampanyaId)
            throws IOException {
        requireValidContractAddress();

        Function function = new Function(
                "kampanyaToplamlari",
                Arrays.asList(new Uint256(kampanyaId)),
                Arrays.asList(new TypeReference<Uint256>() {})
        );

        String encodedFunction = FunctionEncoder.encode(function);

        EthCall response = web3j.ethCall(
                Transaction.createEthCallTransaction(
                        null,
                        contractAddress,
                        encodedFunction
                ),
                DefaultBlockParameterName.LATEST
        ).send();
        if (response.hasError()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Kampanya bağış toplamı RPC üzerinden okunamadı."
            );
        }

        List<org.web3j.abi.datatypes.Type> sonuc =
                FunctionReturnDecoder.decode(
                        response.getValue(),
                        function.getOutputParameters()
                );

        if (sonuc.isEmpty()) {
            throw new IllegalStateException(
                    "Kampanya bağış bilgisi alınamadı."
            );
        }

        return (BigInteger) sonuc.get(0).getValue();
    }

    private void requireValidContractAddress() {
        if (contractAddress == null || !contractAddress.matches(ADDRESS_PATTERN)) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Geçerli bağış sözleşmesi adresi yapılandırılmamış."
            );
        }
    }
    public org.web3j.protocol.core.methods.response.TransactionReceipt
    islemMakbuzuGetir(String transactionHash) throws java.io.IOException {

        var cevap = web3j.ethGetTransactionReceipt(transactionHash).send();

        return cevap.getTransactionReceipt().orElse(null);
    }

}
