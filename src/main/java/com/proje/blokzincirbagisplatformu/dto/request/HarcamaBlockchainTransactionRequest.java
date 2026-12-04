package com.proje.blokzincirbagisplatformu.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record HarcamaBlockchainTransactionRequest(
        @NotBlank
        @Pattern(regexp = "^0x[0-9a-fA-F]{64}$")
        String transactionHash
) {
}
