package com.proje.blokzincirbagisplatformu.dto.request;

import com.proje.blokzincirbagisplatformu.model.enums.KurumBasvuruDurumu;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record KurumBasvuruKararRequest(
        @NotNull KurumBasvuruDurumu karar,
        @Size(max = 1000) String aciklama
) {
}
