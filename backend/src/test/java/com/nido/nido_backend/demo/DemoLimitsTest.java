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

import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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

    @Test
    void aDemoCannotCreateMoreThanFiftyTopicsAcrossItsSpaces() throws Exception {
        String demo = "Bearer " + JsonPath.read(mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
        List<String> spaceIds = JsonPath.read(mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.content[*].spaceId");
        for (int i = 7; i <= 50; i++) {
            mockMvc.perform(post("/api/topic/create").with(csrf())
                            .header(HttpHeaders.AUTHORIZATION, demo)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Topic " + i + "\",\"color\":\"blue\",\"spaceId\":\"" + spaceIds.get(i % 3) + "\"}"))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/topic/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Topic 51\",\"color\":\"blue\",\"spaceId\":\"" + spaceIds.get(0) + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("demo_limit_reached"))
                .andExpect(jsonPath("$.error_description").value("This demo reached its limit of 50 topics"));

        mockMvc.perform(get("/api/space/content").param("spaceId", spaceIds.get(0))
                        .header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..[?(@.name == 'Topic 48')]").isNotEmpty())
                .andExpect(jsonPath("$..[?(@.name == 'Topic 51')]").isEmpty());
    }

    @Test
    void aDemoCannotCreateMoreThanFiftyNotesAcrossItsSpaces() throws Exception {
        String demo = "Bearer " + JsonPath.read(mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
        List<String> spaceIds = JsonPath.read(mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.content[*].spaceId");
        for (int i = 4; i <= 50; i++) {
            mockMvc.perform(post("/api/note/create").with(csrf())
                            .header(HttpHeaders.AUTHORIZATION, demo)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Note " + i + "\",\"content\":[],\"isIntro\":false,\"spaceId\":\"" + spaceIds.get(i % 3) + "\"}"))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/note/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Note 51\",\"content\":[],\"isIntro\":false,\"spaceId\":\"" + spaceIds.get(0) + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("demo_limit_reached"))
                .andExpect(jsonPath("$.error_description").value("This demo reached its limit of 50 notes"));

        mockMvc.perform(get("/api/space/content").param("spaceId", spaceIds.get(0))
                        .header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..[?(@.title == 'Note 48')]").isNotEmpty())
                .andExpect(jsonPath("$..[?(@.title == 'Note 51')]").isEmpty());
    }

    @Test
    void deletedSpacesTopicsAndNotesStillCountTowardTheDemoLimits() throws Exception {
        String demo = "Bearer " + JsonPath.read(mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
        List<String> spaceIds = JsonPath.read(mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.content[*].spaceId");
        for (int i = 4; i <= 10; i++) {
            mockMvc.perform(post("/api/space/create").with(csrf())
                            .header(HttpHeaders.AUTHORIZATION, demo)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Space " + i + "\"}"))
                    .andExpect(status().isOk());
        }
        String topicId = null;
        for (int i = 7; i <= 50; i++) {
            topicId = JsonPath.read(mockMvc.perform(post("/api/topic/create").with(csrf())
                            .header(HttpHeaders.AUTHORIZATION, demo)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Topic " + i + "\",\"color\":\"blue\",\"spaceId\":\"" + spaceIds.get(0) + "\"}"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(), "$.topicId");
        }
        String noteId = null;
        for (int i = 4; i <= 50; i++) {
            noteId = JsonPath.read(mockMvc.perform(post("/api/note/create").with(csrf())
                            .header(HttpHeaders.AUTHORIZATION, demo)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Note " + i + "\",\"content\":[],\"isIntro\":false,\"spaceId\":\"" + spaceIds.get(0) + "\"}"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(), "$.noteId");
        }

        mockMvc.perform(delete("/api/topic/delete/{topicId}", topicId).with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/note/{noteId}", noteId).with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/space/delete/{spaceId}", spaceIds.get(1)).with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/space/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Space 11\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("demo_limit_reached"));
        mockMvc.perform(post("/api/topic/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Topic 51\",\"color\":\"blue\",\"spaceId\":\"" + spaceIds.get(0) + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("demo_limit_reached"));
        mockMvc.perform(post("/api/note/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Note 51\",\"content\":[],\"isIntro\":false,\"spaceId\":\"" + spaceIds.get(0) + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("demo_limit_reached"));
    }

    @Test
    void aDemoCannotCreateANoteOver100Kb() throws Exception {
        String demo = "Bearer " + JsonPath.read(mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
        String spaceId = JsonPath.read(mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.content[0].spaceId");
        String contentOfExactly100Kb = "[\"" + "a".repeat(102_396) + "\"]";
        String contentOneByteOver = "[\"" + "a".repeat(102_397) + "\"]";
        mockMvc.perform(post("/api/note/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"At the limit\",\"content\":" + contentOfExactly100Kb + ",\"isIntro\":false,\"spaceId\":\"" + spaceId + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/note/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Over the limit\",\"content\":" + contentOneByteOver + ",\"isIntro\":false,\"spaceId\":\"" + spaceId + "\"}"))
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.error").value("demo_note_too_large"))
                .andExpect(jsonPath("$.error_description").value("This note is too large for the demo, the limit is 100 KB"));

        mockMvc.perform(get("/api/space/content").param("spaceId", spaceId)
                        .header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..[?(@.title == 'At the limit')]").isNotEmpty())
                .andExpect(jsonPath("$..[?(@.title == 'Over the limit')]").isEmpty());
    }

    @Test
    void aDemoCannotSaveNoteContentOver100Kb() throws Exception {
        String demo = "Bearer " + JsonPath.read(mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
        String spaceId = JsonPath.read(mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.content[0].spaceId");
        String noteId = JsonPath.read(mockMvc.perform(post("/api/note/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Edited\",\"content\":[],\"isIntro\":false,\"spaceId\":\"" + spaceId + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.noteId");
        String contentOfExactly100Kb = "[\"" + "a".repeat(102_396) + "\"]";
        String contentOneByteOver = "[\"" + "b".repeat(102_397) + "\"]";
        mockMvc.perform(patch("/api/note/{noteId}", noteId).with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":" + contentOfExactly100Kb + ",\"version\":0}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/note/{noteId}", noteId).with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":" + contentOneByteOver + ",\"version\":1}"))
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.error").value("demo_note_too_large"))
                .andExpect(jsonPath("$.error_description").value("This note is too large for the demo, the limit is 100 KB"));

        mockMvc.perform(get("/api/note/{noteId}", noteId).header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.content[0]").value("a".repeat(102_396)));
    }

    @Test
    void noteSizeIsMeasuredInUtf8Bytes() throws Exception {
        String demo = "Bearer " + JsonPath.read(mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
        String spaceId = JsonPath.read(mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.content[0].spaceId");
        String contentOfExactly100Kb = "[\"" + "\u00e9".repeat(51_198) + "\"]";
        String contentTwoBytesOver = "[\"" + "\u00e9".repeat(51_199) + "\"]";
        mockMvc.perform(post("/api/note/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"At the limit\",\"content\":" + contentOfExactly100Kb + ",\"isIntro\":false,\"spaceId\":\"" + spaceId + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/note/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Over the limit\",\"content\":" + contentTwoBytesOver + ",\"isIntro\":false,\"spaceId\":\"" + spaceId + "\"}"))
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.error").value("demo_note_too_large"));
    }

    @Test
    void aRegularAccountCanGoOverEveryDemoLimit() throws Exception {
        mockMvc.perform(post("/auth/signup").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Regular\",\"lastName\":\"User\",\"email\":\"regular-limits@nido.test\",\"password\":\"password123\"}"))
                .andExpect(status().isOk());
        String regular = "Bearer " + JsonPath.read(mockMvc.perform(post("/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"regular-limits@nido.test\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
        String spaceId = null;
        for (int i = 1; i <= 11; i++) {
            spaceId = JsonPath.read(mockMvc.perform(post("/api/space/create").with(csrf())
                            .header(HttpHeaders.AUTHORIZATION, regular)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Space " + i + "\"}"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(), "$.spaceId");
        }
        for (int i = 1; i <= 51; i++) {
            mockMvc.perform(post("/api/topic/create").with(csrf())
                            .header(HttpHeaders.AUTHORIZATION, regular)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Topic " + i + "\",\"color\":\"blue\",\"spaceId\":\"" + spaceId + "\"}"))
                    .andExpect(status().isOk());
        }
        for (int i = 1; i <= 50; i++) {
            mockMvc.perform(post("/api/note/create").with(csrf())
                            .header(HttpHeaders.AUTHORIZATION, regular)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Note " + i + "\",\"content\":[],\"isIntro\":false,\"spaceId\":\"" + spaceId + "\"}"))
                    .andExpect(status().isOk());
        }
        String contentOver100Kb = "[\"" + "a".repeat(102_397) + "\"]";

        String noteId = JsonPath.read(mockMvc.perform(post("/api/note/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, regular)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Note 51\",\"content\":" + contentOver100Kb + ",\"isIntro\":false,\"spaceId\":\"" + spaceId + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.noteId");
        mockMvc.perform(patch("/api/note/{noteId}", noteId).with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, regular)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":" + contentOver100Kb + ",\"version\":0}"))
                .andExpect(status().isOk());
    }

    @Test
    void aDemoAtTheTopicLimitGetsNotFoundForAnUnknownSpace() throws Exception {
        String demo = "Bearer " + JsonPath.read(mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
        String spaceId = JsonPath.read(mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.content[0].spaceId");
        for (int i = 7; i <= 50; i++) {
            mockMvc.perform(post("/api/topic/create").with(csrf())
                            .header(HttpHeaders.AUTHORIZATION, demo)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Topic " + System.nanoTime() + "\",\"color\":\"blue\",\"spaceId\":\"" + spaceId + "\"}"))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/topic/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Topic " + System.nanoTime() + "\",\"color\":\"blue\",\"spaceId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }

    @Test
    void aDemoAtTheNoteLimitGetsNotFoundForAnUnknownSpace() throws Exception {
        String demo = "Bearer " + JsonPath.read(mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
        String spaceId = JsonPath.read(mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.content[0].spaceId");
        for (int i = 4; i <= 50; i++) {
            mockMvc.perform(post("/api/note/create").with(csrf())
                            .header(HttpHeaders.AUTHORIZATION, demo)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Note " + System.nanoTime() + "\",\"content\":[],\"isIntro\":false,\"spaceId\":\"" + spaceId + "\"}"))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/note/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, demo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Note " + System.nanoTime() + "\",\"content\":[],\"isIntro\":false,\"spaceId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }
}
