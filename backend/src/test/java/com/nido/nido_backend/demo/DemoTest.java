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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
}
