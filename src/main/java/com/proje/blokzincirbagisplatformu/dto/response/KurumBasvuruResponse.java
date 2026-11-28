package com.proje.blokzincirbagisplatformu.dto.response;

import com.proje.blokzincirbagisplatformu.model.enums.KurumBasvuruDurumu;

import java.time.LocalDateTime;

public record KurumBasvuruResponse(
        Long id,
        String kurumAdi,
        String vergiNumarasi,
        String adres,
        String telefon,
        String email,
        String aciklama,
        Long basvuranId,
        String basvuranAdSoyad,
        KurumBasvuruDurumu durum,
        String kararAciklamasi,
        LocalDateTime basvuruTarihi,
        LocalDateTime kararTarihi
) {
}
