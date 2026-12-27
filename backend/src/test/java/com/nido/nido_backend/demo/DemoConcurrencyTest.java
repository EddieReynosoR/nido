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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
}
