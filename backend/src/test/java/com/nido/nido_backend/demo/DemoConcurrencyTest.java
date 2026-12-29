package com.nido.nido_backend.demo;

import com.jayway.jsonpath.JsonPath;
import com.nido.nido_backend.auth.JwtService;
import com.nido.nido_backend.refresh_token.RefreshTokenRepository;
import com.nido.nido_backend.user.UserRepository;
import com.nido.nido_backend.user.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DemoConcurrencyTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private final List<UUID> startedDemos = new CopyOnWriteArrayList<>();

    @BeforeEach
    void endRunningDemos() {
        transactionTemplate.executeWithoutResult(transaction ->
                userRepository.getActiveDemoUsers(Instant.now()).forEach(userId -> {
                    refreshTokenRepository.deleteByUserId(userId);
                    userService.deleteUser(userId);
                }));
    }

    @AfterEach
    void deleteStartedDemos() {
        startedDemos.forEach(userRepository::deleteById);
    }

    @Test
    void demosStartedAtTheSameMomentLeaveTenRunning() throws Exception {
        CountDownLatch startTogether = new CountDownLatch(1);
        Callable<Void> startDemo = () -> {
            startTogether.await();
            String response = mockMvc.perform(post("/auth/demo").with(csrf()))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            startedDemos.add(UUID.fromString(jwtService.extractUserId(JsonPath.read(response, "$.accessToken"))));
            return null;
        };
        for (int i = 0; i < 9; i++) {
            String response = mockMvc.perform(post("/auth/demo").with(csrf()))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            startedDemos.add(UUID.fromString(jwtService.extractUserId(JsonPath.read(response, "$.accessToken"))));
        }

        try (ExecutorService visitors = Executors.newFixedThreadPool(2)) {
            Future<Void> firstVisitor = visitors.submit(startDemo);
            Future<Void> secondVisitor = visitors.submit(startDemo);
            startTogether.countDown();
            firstVisitor.get(30, TimeUnit.SECONDS);
            secondVisitor.get(30, TimeUnit.SECONDS);
        }

        long running = startedDemos.stream()
                .filter(userId -> userRepository.findByUserId(userId).isPresent())
                .count();
        assertEquals(10, running);
    }

    @Test
    void spacesCreatedAtTheSameMomentCannotGoOverTheDemoLimit() throws Exception {
        String response = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(response, "$.accessToken");
        startedDemos.add(UUID.fromString(jwtService.extractUserId(accessToken)));
        String demo = "Bearer " + accessToken;
        for (int i = 4; i <= 9; i++) {
            mockMvc.perform(post("/api/space/create").with(csrf())
                            .header(HttpHeaders.AUTHORIZATION, demo)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Space " + i + "\"}"))
                    .andExpect(status().isOk());
        }
        CountDownLatch startTogether = new CountDownLatch(1);
        List<Integer> statuses = new CopyOnWriteArrayList<>();

        try (ExecutorService requests = Executors.newFixedThreadPool(5)) {
            List<Future<Void>> creations = new ArrayList<>();
            for (int i = 10; i <= 14; i++) {
                String body = "{\"name\":\"Space " + i + "\"}";
                creations.add(requests.submit(() -> {
                    startTogether.await();
                    statuses.add(mockMvc.perform(post("/api/space/create").with(csrf())
                                    .header(HttpHeaders.AUTHORIZATION, demo)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(body))
                            .andReturn().getResponse().getStatus());
                    return null;
                }));
            }
            startTogether.countDown();
            for (Future<Void> creation : creations) {
                creation.get(30, TimeUnit.SECONDS);
            }
        }

        assertEquals(List.of(200, 409, 409, 409, 409), statuses.stream().sorted().toList());
        mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(10));
    }

    @Test
    void topicsCreatedAtTheSameMomentCannotGoOverTheDemoLimit() throws Exception {
        String response = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(response, "$.accessToken");
        startedDemos.add(UUID.fromString(jwtService.extractUserId(accessToken)));
        String demo = "Bearer " + accessToken;
        String spaceId = JsonPath.read(mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.content[0].spaceId");
        for (int i = 7; i <= 49; i++) {
            mockMvc.perform(post("/api/topic/create").with(csrf())
                            .header(HttpHeaders.AUTHORIZATION, demo)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Topic " + i + "\",\"color\":\"blue\",\"spaceId\":\"" + spaceId + "\"}"))
                    .andExpect(status().isOk());
        }
        CountDownLatch startTogether = new CountDownLatch(1);
        List<Integer> statuses = new CopyOnWriteArrayList<>();

        try (ExecutorService requests = Executors.newFixedThreadPool(5)) {
            List<Future<Void>> creations = new ArrayList<>();
            for (int i = 50; i <= 54; i++) {
                String body = "{\"name\":\"Topic " + i + "\",\"color\":\"blue\",\"spaceId\":\"" + spaceId + "\"}";
                creations.add(requests.submit(() -> {
                    startTogether.await();
                    statuses.add(mockMvc.perform(post("/api/topic/create").with(csrf())
                                    .header(HttpHeaders.AUTHORIZATION, demo)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(body))
                            .andReturn().getResponse().getStatus());
                    return null;
                }));
            }
            startTogether.countDown();
            for (Future<Void> creation : creations) {
                creation.get(30, TimeUnit.SECONDS);
            }
        }

        assertEquals(List.of(200, 409, 409, 409, 409), statuses.stream().sorted().toList());
    }

    @Test
    void notesCreatedAtTheSameMomentCannotGoOverTheDemoLimit() throws Exception {
        String response = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(response, "$.accessToken");
        startedDemos.add(UUID.fromString(jwtService.extractUserId(accessToken)));
        String demo = "Bearer " + accessToken;
        String spaceId = JsonPath.read(mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, demo))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.content[0].spaceId");
        for (int i = 4; i <= 49; i++) {
            mockMvc.perform(post("/api/note/create").with(csrf())
                            .header(HttpHeaders.AUTHORIZATION, demo)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Note " + i + "\",\"content\":[],\"isIntro\":false,\"spaceId\":\"" + spaceId + "\"}"))
                    .andExpect(status().isOk());
        }
        CountDownLatch startTogether = new CountDownLatch(1);
        List<Integer> statuses = new CopyOnWriteArrayList<>();

        try (ExecutorService requests = Executors.newFixedThreadPool(5)) {
            List<Future<Void>> creations = new ArrayList<>();
            for (int i = 50; i <= 54; i++) {
                String body = "{\"title\":\"Note " + i + "\",\"content\":[],\"isIntro\":false,\"spaceId\":\"" + spaceId + "\"}";
                creations.add(requests.submit(() -> {
                    startTogether.await();
                    statuses.add(mockMvc.perform(post("/api/note/create").with(csrf())
                                    .header(HttpHeaders.AUTHORIZATION, demo)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(body))
                            .andReturn().getResponse().getStatus());
                    return null;
                }));
            }
            startTogether.countDown();
            for (Future<Void> creation : creations) {
                creation.get(30, TimeUnit.SECONDS);
            }
        }

        assertEquals(List.of(200, 409, 409, 409, 409), statuses.stream().sorted().toList());
    }
}
