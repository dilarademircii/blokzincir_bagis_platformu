
package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.config.SecurityConfig;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.service.JwtService;
import com.proje.blokzincirbagisplatformu.service.CuzdanService;
import com.proje.blokzincirbagisplatformu.mapper.CuzdanMapper;

import com.proje.blokzincirbagisplatformu.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CuzdanController.class)
@Import(SecurityConfig.class)
class CuzdanGuvenlikTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CuzdanService cuzdanService;

    @MockBean
    private CuzdanMapper cuzdanMapper;

    // JWT filtresini MOCK'LAMA!
    // Yalnızca filtrenin bağımlılıklarını mock'la.
    @MockBean
    private JwtService jwtService;

    @MockBean
    private CuzdanRepository cuzdanRepository;

    @Test
    @WithMockUser(roles = "BAGISCI")
    void bagisciCuzdanGeriYukleyememeli() throws Exception {
        mockMvc.perform(patch("/api/cuzdanlar/106/geri-yukle"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "SISTEM_YONETICISI")
    void yoneticiCuzdanGeriYukleyebilmeli() throws Exception {
        mockMvc.perform(patch("/api/cuzdanlar/106/geri-yukle"))
                .andExpect(status().isOk());
    }

    @Test
    void tokenOlmadanCuzdanGeriYuklenememeli() throws Exception {
        mockMvc.perform(patch("/api/cuzdanlar/106/geri-yukle"))
                .andExpect(status().isUnauthorized());
    }
}
