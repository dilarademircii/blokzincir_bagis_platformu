package com.proje.blokzincirbagisplatformu.dto.response;

public record HarcamaBlockchainCallResponse(
        String contractAddress,
        long chainId,
        String functionName,
        String calldata,
        String amountWei,
        String evidenceHash
) {
}
