package com.proje.blokzincirbagisplatformu.dto.response;

import java.time.LocalDateTime;

public record KurumBasvuruBelgesiResponse(
        Long id,
        Long basvuruId,
        String dosyaAdi,
        String dosyaHash,
        Long yukleyenId,
        LocalDateTime yuklenmeTarihi
) {
}
