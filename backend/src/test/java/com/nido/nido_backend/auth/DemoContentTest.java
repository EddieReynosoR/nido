package com.nido.nido_backend.auth;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DemoContentTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void aNewDemoComesWithExampleSpacesNestedTopicsAndNotes() throws Exception {
        String demo = "Bearer " + JsonPath.read(mockMvc.perform(post("/auth/demo").with(csrf()))
                .andReturn().getResponse().getContentAsString(), "$.accessToken");

        String spaces = mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertEquals(List.of("AWS", "Cybersecurity", "DevOps"), JsonPath.read(spaces, "$.content[*].name"));

        List<String> spaceIds = JsonPath.read(spaces, "$.content[*].spaceId");
        for (String spaceId : spaceIds) {
            String content = mockMvc.perform(get("/api/space/content").param("spaceId", spaceId)
                            .header(HttpHeaders.AUTHORIZATION, demo))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            List<Object> subtopics = JsonPath.read(content, "$.topics[*].topics[*]");
            List<Object> noteTitles = JsonPath.read(content, "$..title");

            assertFalse(subtopics.isEmpty());
            assertFalse(noteTitles.isEmpty());
        }
    }
}
