package com.nido.nido_backend.demo;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DemoLimitsTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void aDemoCannotCreateMoreThanTenSpaces() throws Exception {
        String demo = "Bearer " + JsonPath.read(mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
        for (int i = 4; i <= 10; i++) {
            mockMvc.perform(post("/api/space/create").with(csrf())
                            .header(HttpHeaders.AUTHORIZATION, demo)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Space " + i + "\"}"))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/space/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Space 11\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("demo_limit_reached"))
                .andExpect(jsonPath("$.error_description").value("This demo reached its limit of 10 spaces"));

        mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(10));
    }
}
