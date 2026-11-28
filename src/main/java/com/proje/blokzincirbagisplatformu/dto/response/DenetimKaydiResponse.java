package com.proje.blokzincirbagisplatformu.dto.response;

import java.time.LocalDateTime;

public record DenetimKaydiResponse(
        Long id,
        Long kullaniciId,
        String islemTuru,
        String varlikTuru,
        Long varlikId,
        LocalDateTime islemTarihi
) {
}