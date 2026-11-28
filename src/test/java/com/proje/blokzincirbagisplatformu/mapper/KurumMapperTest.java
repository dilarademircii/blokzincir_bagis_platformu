package com.proje.blokzincirbagisplatformu.mapper;

import com.proje.blokzincirbagisplatformu.dto.request.KurumGuncelleRequest;
import com.proje.blokzincirbagisplatformu.model.Kurum;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KurumMapperTest {

    private final KurumMapper mapper = Mappers.getMapper(KurumMapper.class);

    @Test
    void updateRequestCannotChangeActiveStatus() {
        Kurum institution = new Kurum();
        institution.setAktif(true);

        mapper.guncelleRequestToEntity(
                new KurumGuncelleRequest(
                        null, null, null, null, null, null, false),
                institution);

        assertEquals(true, institution.getAktif());
    }
}
