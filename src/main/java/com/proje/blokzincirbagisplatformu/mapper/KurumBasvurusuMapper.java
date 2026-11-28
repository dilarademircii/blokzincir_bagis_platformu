package com.proje.blokzincirbagisplatformu.mapper;

import com.proje.blokzincirbagisplatformu.dto.response.KurumBasvuruResponse;
import com.proje.blokzincirbagisplatformu.model.KurumBasvurusu;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = ProjectMapperConfig.class)
public interface KurumBasvurusuMapper {

    @Mapping(
            target = "basvuranAdSoyad",
            expression = "java(basvuru.getBasvuran().getAd() + \" \" + basvuru.getBasvuran().getSoyad())"
    )
    KurumBasvuruResponse entityToResponse(KurumBasvurusu basvuru);
}
