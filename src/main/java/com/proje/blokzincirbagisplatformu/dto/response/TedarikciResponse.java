
package com.proje.blokzincirbagisplatformu.dto.response;

import java.time.LocalDateTime;

public record TedarikciResponse(

        Long id,
        String firmaAdi,
        String vergiNumarasi,
        String email,
        String telefon,
        String adres,
        String cuzdanAdresi,
        Long kurumId,
        Boolean aktif,
        LocalDateTime olusturmaTarihi

) {}
