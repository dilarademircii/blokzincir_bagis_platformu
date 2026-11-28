package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.dto.response.DenetimKaydiResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface DenetimSorguService {

    Page<DenetimKaydiResponse> filtrele(
            String cuzdanAdresi,
            LocalDateTime baslangic,
            LocalDateTime bitis,
            String islemTuru,
            Long kullaniciId,
            String varlikTuru,
            Long varlikId,
            Pageable pageable);

    DenetimKaydiResponse detayGetir(String cuzdanAdresi, Long kayitId);
}
