package com.nido.nido_backend.demo;

import com.jayway.jsonpath.JsonPath;
import com.nido.nido_backend.auth.JwtService;
import com.nido.nido_backend.refresh_token.RefreshTokenEntity;
import com.nido.nido_backend.refresh_token.RefreshTokenRepository;
import com.nido.nido_backend.user.UserEntity;
import com.nido.nido_backend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DemoTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private EntityManager entityManager;

    @MockitoSpyBean
    private DemoContentSeeder demoContentSeeder;

    @Test
    void startingADemoWithTenRunningEndsTheOneClosestToExpiring() throws Exception {
        userRepository.findAll().stream()
                .filter(UserEntity::isDemo)
                .forEach(user -> user.setDeletedAt(Instant.now()));
        List<UUID> runningDemos = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            String response = mockMvc.perform(post("/auth/demo").with(csrf()))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            UUID userId = UUID.fromString(jwtService.extractUserId(JsonPath.read(response, "$.accessToken")));
            RefreshTokenEntity refreshToken = refreshTokenRepository.findByUserId(userId).orElseThrow();
            refreshToken.setExpiresAt(Instant.now().plus(i == 4 ? 5 : 30 + i, ChronoUnit.MINUTES));
            refreshTokenRepository.saveAndFlush(refreshToken);
            runningDemos.add(userId);
        }
        UUID closestToExpiring = runningDemos.get(4);

        mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk());

        List<UUID> endedDemos = runningDemos.stream()
                .filter(userId -> userRepository.findByUserId(userId).isEmpty())
                .toList();
        assertEquals(List.of(closestToExpiring), endedDemos);
    }

    @Test
    void startingADemoWithTenRunningStartsTheNewDemoNormally() throws Exception {
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(post("/auth/demo").with(csrf()))
                    .andExpect(status().isOk());
        }

        MockHttpServletResponse demo = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        String accessToken = JsonPath.read(demo.getContentAsString(), "$.accessToken");

        mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isNotEmpty());
        mockMvc.perform(post("/auth/refresh").with(csrf()).cookie(demo.getCookie("refreshToken")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void aDemoEndedToMakeRoomRejectsItsAccessTokenAndItsSessionRenewal() throws Exception {
        userRepository.findAll().stream()
                .filter(UserEntity::isDemo)
                .forEach(user -> user.setDeletedAt(Instant.now()));
        MockHttpServletResponse endedDemo = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        String accessToken = JsonPath.read(endedDemo.getContentAsString(), "$.accessToken");
        UUID userId = UUID.fromString(jwtService.extractUserId(accessToken));
        RefreshTokenEntity refreshToken = refreshTokenRepository.findByUserId(userId).orElseThrow();
        refreshToken.setExpiresAt(Instant.now().plus(5, ChronoUnit.MINUTES));
        refreshTokenRepository.saveAndFlush(refreshToken);
        for (int i = 0; i < 9; i++) {
            mockMvc.perform(post("/auth/demo").with(csrf()))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk());
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("account_unavailable"));
        mockMvc.perform(post("/auth/refresh").with(csrf()).cookie(endedDemo.getCookie("refreshToken")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("refresh_token_invalid"));
    }

    @Test
    void startingADemoWithNineRunningEndsNoDemo() throws Exception {
        userRepository.findAll().stream()
                .filter(UserEntity::isDemo)
                .forEach(user -> user.setDeletedAt(Instant.now()));
        List<UUID> runningDemos = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            String response = mockMvc.perform(post("/auth/demo").with(csrf()))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            runningDemos.add(UUID.fromString(jwtService.extractUserId(JsonPath.read(response, "$.accessToken"))));
        }

        mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk());

        List<UUID> endedDemos = runningDemos.stream()
                .filter(userId -> userRepository.findByUserId(userId).isEmpty())
                .toList();
        assertEquals(List.of(), endedDemos);
    }

    @Test
    void demosWhoseHourHasPassedDoNotCountTowardTheLimit() throws Exception {
        userRepository.findAll().stream()
                .filter(UserEntity::isDemo)
                .forEach(user -> user.setDeletedAt(Instant.now()));
        List<UUID> demos = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            String response = mockMvc.perform(post("/auth/demo").with(csrf()))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            demos.add(UUID.fromString(jwtService.extractUserId(JsonPath.read(response, "$.accessToken"))));
        }
        RefreshTokenEntity refreshToken = refreshTokenRepository.findByUserId(demos.get(4)).orElseThrow();
        refreshToken.setExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));
        refreshTokenRepository.saveAndFlush(refreshToken);

        mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk());

        List<UUID> endedDemos = demos.stream()
                .filter(userId -> userRepository.findByUserId(userId).isEmpty())
                .toList();
        assertEquals(List.of(), endedDemos);
    }

    @Test
    void endedDemosDoNotCountTowardTheLimit() throws Exception {
        userRepository.findAll().stream()
                .filter(UserEntity::isDemo)
                .forEach(user -> user.setDeletedAt(Instant.now()));
        MockHttpServletResponse endedDemo = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        List<UUID> runningDemos = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            String response = mockMvc.perform(post("/auth/demo").with(csrf()))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            runningDemos.add(UUID.fromString(jwtService.extractUserId(JsonPath.read(response, "$.accessToken"))));
        }
        mockMvc.perform(post("/auth/logout").with(csrf()).cookie(endedDemo.getCookie("refreshToken")))
                .andExpect(status().isNoContent());
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk());

        List<UUID> demosEndedToMakeRoom = runningDemos.stream()
                .filter(userId -> userRepository.findByUserId(userId).isEmpty())
                .toList();
        assertEquals(List.of(), demosEndedToMakeRoom);
    }

    @Test
    void regularAccountsDoNotCountTowardTheLimit() throws Exception {
        userRepository.findAll().stream()
                .filter(UserEntity::isDemo)
                .forEach(user -> user.setDeletedAt(Instant.now()));
        mockMvc.perform(post("/auth/signup").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ana\",\"lastName\":\"Lopez\","
                                + "\"email\":\"ana@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk());
        List<UUID> runningDemos = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            String response = mockMvc.perform(post("/auth/demo").with(csrf()))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            runningDemos.add(UUID.fromString(jwtService.extractUserId(JsonPath.read(response, "$.accessToken"))));
        }

        mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk());

        List<UUID> endedDemos = runningDemos.stream()
                .filter(userId -> userRepository.findByUserId(userId).isEmpty())
                .toList();
        assertEquals(List.of(), endedDemos);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void aDemoThatFailsToStartDoesNotEndAnyDemo() throws Exception {
        assertEquals(List.of(), userRepository.getActiveDemoUsers(Instant.now()), "the test needs no demos running");
        List<UUID> runningDemos = new ArrayList<>();
        try {
            for (int i = 0; i < 10; i++) {
                String response = mockMvc.perform(post("/auth/demo").with(csrf()))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString();
                runningDemos.add(UUID.fromString(jwtService.extractUserId(JsonPath.read(response, "$.accessToken"))));
            }
            doThrow(new IllegalStateException("Seeding failed")).when(demoContentSeeder).seed(anyString());

            mockMvc.perform(post("/auth/demo").with(csrf()))
                    .andExpect(status().isInternalServerError());

            List<UUID> endedDemos = runningDemos.stream()
                    .filter(userId -> userRepository.findByUserId(userId).isEmpty()
                            || refreshTokenRepository.findByUserId(userId).isEmpty())
                    .toList();
            assertEquals(List.of(), endedDemos);
        } finally {
            runningDemos.forEach(userRepository::deleteById);
        }
    }
}
