package com.proje.blokzincirbagisplatformu.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.response.EthChainId;
import org.web3j.protocol.core.methods.response.EthGetCode;
import org.web3j.protocol.core.Request;

import java.math.BigInteger;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class HarcamaBlockchainKontrolServiceTest {

    private static final String CONTRACT =
            "0xddd2a492430c73f090fb08bd48afba6e9366c9e0";

    @Test
    void reportsSepoliaContractWithBytecode() throws Exception {
        Web3j web3j = mock(Web3j.class);
        Request<?, EthChainId> chainRequest = mock(Request.class);
        EthChainId chainResponse = new EthChainId();
        chainResponse.setResult("0xaa36a7");
        doReturn(chainRequest).when(web3j).ethChainId();
        when(chainRequest.send()).thenReturn(chainResponse);

        Request<?, EthGetCode> codeRequest = mock(Request.class);
        EthGetCode codeResponse = new EthGetCode();
        codeResponse.setResult("0x60016000");
        doReturn(codeRequest).when(web3j).ethGetCode(
                CONTRACT, DefaultBlockParameterName.LATEST);
        when(codeRequest.send()).thenReturn(codeResponse);

        Map<String, Object> result =
                new HarcamaBlockchainKontrolService(web3j, CONTRACT)
                        .kontrolEt();

        assertEquals(BigInteger.valueOf(11155111L), result.get("agId"));
        assertEquals(CONTRACT, result.get("sozlesmeAdresi"));
        assertTrue((Boolean) result.get("sozlesmeDagitilmis"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0x", "0x0"})
    void reportsNotDeployedWhenAddressHasNoCode(String code)
            throws Exception {
        Web3j web3j = mock(Web3j.class, RETURNS_DEEP_STUBS);
        when(web3j.ethChainId().send().getChainId())
                .thenReturn(BigInteger.valueOf(11155111L));
        when(web3j.ethGetCode(
                CONTRACT, DefaultBlockParameterName.LATEST)
                .send().getCode()).thenReturn(code);

        Map<String, Object> result =
                new HarcamaBlockchainKontrolService(web3j, CONTRACT)
                        .kontrolEt();

        assertFalse((Boolean) result.get("sozlesmeDagitilmis"));
    }

    @Test
    void rejectsMissingOrInvalidContractAddressBeforeRpcCalls() {
        Web3j web3j = mock(Web3j.class);
        HarcamaBlockchainKontrolService service =
                new HarcamaBlockchainKontrolService(web3j, "");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, service::kontrolEt);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode());
        verifyNoInteractions(web3j);
    }

    @Test
    void rejectsRpcConnectedToAnotherNetworkBeforeReadingCode()
            throws Exception {
        Web3j web3j = mock(Web3j.class, RETURNS_DEEP_STUBS);
        when(web3j.ethChainId().send().getChainId())
                .thenReturn(BigInteger.ONE);
        HarcamaBlockchainKontrolService service =
                new HarcamaBlockchainKontrolService(web3j, CONTRACT);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, service::kontrolEt);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode());
        verify(web3j, never()).ethGetCode(
                anyString(), any());
    }
}
