package com.proje.blokzincirbagisplatformu.exception;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerMockMvcTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new BindingTestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void malformedJsonReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/binding/body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.kod").value("GECERSIZ_ISTEK"));
    }

    @Test
    void invalidEnumReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/binding/enum").param("value", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.kod").value("GECERSIZ_PARAMETRE"));
    }

    @Test
    void wrongParameterTypeReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/binding/integer").param("value", "not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.kod").value("GECERSIZ_PARAMETRE"));
    }

    @Test
    void invalidDtoReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/binding/body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.kod").value("DOGRULAMA_HATASI"));
    }

    @Test
    void unexpectedServerErrorRemainsInternalServerError() throws Exception {
        mockMvc.perform(get("/binding/error"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.kod").value("SUNUCU_HATASI"));
    }

    @RestController
    static class BindingTestController {

        @PostMapping("/binding/body")
        Payload body(@Valid @RequestBody Payload payload) {
            return payload;
        }

        @GetMapping("/binding/enum")
        TestEnum enumValue(@RequestParam TestEnum value) {
            return value;
        }

        @GetMapping("/binding/integer")
        Integer integerValue(@RequestParam Integer value) {
            return value;
        }

        @GetMapping("/binding/error")
        void serverError() {
            throw new IllegalStateException("internal");
        }
    }

    public record Payload(@NotBlank String name) {
    }

    enum TestEnum {
        VALID
    }
}
