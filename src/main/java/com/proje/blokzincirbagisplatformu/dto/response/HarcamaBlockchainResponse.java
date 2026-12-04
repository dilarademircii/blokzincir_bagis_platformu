package com.proje.blokzincirbagisplatformu.dto.response;

public record HarcamaBlockchainResponse(
        Long harcamaId,
        String transactionHash,
        String durum,
        Long blockNumber,
        String blockHash
) {
}
