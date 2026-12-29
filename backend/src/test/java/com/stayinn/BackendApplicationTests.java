package com.stayinn;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;

@Import({TestcontainersConfiguration.class, BackendApplicationTests.Probe.class})
@SpringBootTest
@AutoConfigureMockMvc
class BackendApplicationTests {
    @Autowired MockMvc mvc;

    @RestController
    @io.swagger.v3.oas.annotations.Hidden
    static class Probe {
        record Input(@NotBlank String name) {}
        @PostMapping("/probe")
        void fail(@Valid @RequestBody Input body) {
            throw new IllegalStateException("sensitive");
        }
    }

    @Test
    void exportContract() throws Exception {
        var bytes = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
            .andExpect(jsonPath("$.openapi").exists()).andExpect(jsonPath("$.paths['/probe']").doesNotExist())
            .andReturn().getResponse().getContentAsByteArray();
        Files.write(Path.of("target/openapi.json"), bytes);
    }

    @Test
    void unknownApiReturnsJson() throws Exception {
        mvc.perform(get("/api/v1/unknown")).andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void csrfRequired() throws Exception {
        mvc.perform(post("/probe")).andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
    }

    @Test
    void validationAndServerErrorsAreSafe() throws Exception {
        for (String value : new String[]{"", "sensitive"}) {
            int expected = value.isEmpty() ? 400 : 500;
            var result = mvc.perform(post("/probe").with(user("fixture")).with(csrf())
                    .contentType("application/json").content("{\"name\":\"" + value + "\"}"))
                .andExpect(status().is(expected)).andExpect(jsonPath("$.status").value(expected))
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("sensitive"))));
            String id = result.andReturn().getResponse().getHeader("X-Correlation-ID");
            result.andExpect(jsonPath("$.correlationId").value(id));
            if (expected == 400) result.andExpect(jsonPath("$.fieldErrors[0].field").value("name"));
        }
    }
}
