package com.proje.blokzincirbagisplatformu.dto.response;

import java.math.BigDecimal;

public record HarcamaRaporSatiri(
        String paraBirimi,
        BigDecimal gerceklesenToplam,
        BigDecimal onaylananToplam,
        BigDecimal reddedilenToplam,
        Long gerceklesenSayisi,
        Long onaylananSayisi,
        Long reddedilenSayisi
) {
}
