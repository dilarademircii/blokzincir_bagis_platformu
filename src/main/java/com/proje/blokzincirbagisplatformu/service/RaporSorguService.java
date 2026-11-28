package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.dto.response.RaporOzetResponse;

import java.time.LocalDateTime;

public interface RaporSorguService {

    RaporOzetResponse ozetGetir(
            String cuzdanAdresi,
            Long kampanyaId,
            LocalDateTime baslangic,
            LocalDateTime bitis);
}
