package com.nido.nido_backend.auth;

import com.jayway.jsonpath.JsonPath;
import com.nido.nido_backend.user.UserEntity;
import com.nido.nido_backend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import jakarta.servlet.http.Cookie;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DemoSessionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Test
    void startingADemoWithoutCredentialsReturnsAnAccessTokenAndARefreshCookie() throws Exception {
        mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(cookie().exists("refreshToken"))
                .andExpect(cookie().httpOnly("refreshToken", true));
    }

    @Test
    void theDemoAccessTokenSignsInANewDemoUser() throws Exception {
        String response = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String accessToken = JsonPath.read(response, "$.accessToken");

        mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());

        UUID userId = UUID.fromString(jwtService.extractUserId(accessToken));
        UserEntity user = userRepository.findByUserId(userId).orElseThrow();
        assertTrue(user.isDemo());
    }

    @Test
    void startingASecondDemoKeepsTheFirstDemoSessionRenewable() throws Exception {
        Cookie firstDemoCookie = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andReturn()
                .getResponse()
                .getCookie("refreshToken");

        mockMvc.perform(post("/auth/demo").with(csrf()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/auth/refresh").with(csrf()).cookie(firstDemoCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }
}
