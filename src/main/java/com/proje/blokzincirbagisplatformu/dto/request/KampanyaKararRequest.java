package com.proje.blokzincirbagisplatformu.dto.request;

import com.proje.blokzincirbagisplatformu.model.enums.KampanyaDurumu;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record KampanyaKararRequest(
        @NotNull KampanyaDurumu karar,
        @Size(max = 1000) String aciklama
) {
}
