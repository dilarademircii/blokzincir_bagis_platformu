package com.proje.blokzincirbagisplatformu.dto.response;

import java.time.LocalDateTime;
import java.util.List;

public record RaporOzetResponse(
        LocalDateTime baslangic,
        LocalDateTime bitis,
        List<BagisRaporSatiri> bagislar,
        List<HarcamaRaporSatiri> harcamalar
) {
}
