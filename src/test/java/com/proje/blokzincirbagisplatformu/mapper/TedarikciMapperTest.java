package com.proje.blokzincirbagisplatformu.mapper;

import com.proje.blokzincirbagisplatformu.dto.request.TedarikciGuncelleRequest;
import com.proje.blokzincirbagisplatformu.model.Tedarikci;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TedarikciMapperTest {

    private final TedarikciMapper mapper =
            Mappers.getMapper(TedarikciMapper.class);

    @Test
    void updateRequestCannotChangeActiveStatus() {
        Tedarikci supplier = new Tedarikci();
        supplier.setAktif(true);

        mapper.guncelleRequestToEntity(
                new TedarikciGuncelleRequest(
                        null, null, null, null, null, false, null),
                supplier);

        assertEquals(true, supplier.getAktif());
    }
}
