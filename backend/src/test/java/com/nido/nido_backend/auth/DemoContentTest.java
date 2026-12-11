package com.nido.nido_backend.auth;

import com.jayway.jsonpath.JsonPath;
import com.nido.nido_backend.note.NoteRepository;
import com.nido.nido_backend.note.NoteService;
import com.nido.nido_backend.spaces.SpaceRepository;
import com.nido.nido_backend.topic.TopicRepository;
import com.nido.nido_backend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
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

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SpaceRepository spaceRepository;

    @Autowired
    private TopicRepository topicRepository;

    @Autowired
    private NoteRepository noteRepository;

    @MockitoSpyBean
    private NoteService noteService;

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

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void aFailureWhileCreatingExampleContentLeavesNoDemoUserBehind() throws Exception {
        doThrow(new IllegalStateException("Note creation failed"))
                .when(noteService).createNote(any(), any());
        long usersBefore = userRepository.count();
        long spacesBefore = spaceRepository.count();
        long topicsBefore = topicRepository.count();
        long notesBefore = noteRepository.count();

        mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isInternalServerError());

        assertEquals(usersBefore, userRepository.count());
        assertEquals(spacesBefore, spaceRepository.count());
        assertEquals(topicsBefore, topicRepository.count());
        assertEquals(notesBefore, noteRepository.count());
    }
}
