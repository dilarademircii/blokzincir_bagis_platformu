package com.proje.blokzincirbagisplatformu.dto.response;

import java.math.BigDecimal;

public record BagisRaporSatiri(
        String paraBirimi,
        BigDecimal basariliToplam,
        Long basariliSayisi,
        Long basarisizSayisi,
        Long bekleyenSayisi
) {
}
