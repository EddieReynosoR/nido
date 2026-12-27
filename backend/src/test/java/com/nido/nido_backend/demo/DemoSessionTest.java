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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private EntityManager entityManager;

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
                .andExpect(status().isOk());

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

    @Test
    void aDemoUserCannotSeeAnotherDemoUsersSpacesTopicsOrNotes() throws Exception {
        String firstDemo = "Bearer " + JsonPath.read(mockMvc.perform(post("/auth/demo").with(csrf()))
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
        String secondDemo = "Bearer " + JsonPath.read(mockMvc.perform(post("/auth/demo").with(csrf()))
                .andReturn().getResponse().getContentAsString(), "$.accessToken");

        String spaceId = JsonPath.read(mockMvc.perform(post("/api/space/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, firstDemo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Biology\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.spaceId");

        String topicId = JsonPath.read(mockMvc.perform(post("/api/topic/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, firstDemo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Cells\",\"color\":\"ff0000\",\"spaceId\":\"" + spaceId + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.topicId");

        String noteId = JsonPath.read(mockMvc.perform(post("/api/note/create").with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, firstDemo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Mitosis\",\"content\":[],\"spaceId\":\"" + spaceId
                                + "\",\"topicId\":\"" + topicId + "\",\"isIntro\":false}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.noteId");

        mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, secondDemo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.spaceId == '" + spaceId + "')]").isEmpty());

        mockMvc.perform(get("/api/space/content").param("spaceId", spaceId)
                        .header(HttpHeaders.AUTHORIZATION, secondDemo))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/note/" + noteId).header(HttpHeaders.AUTHORIZATION, secondDemo))
                .andExpect(status().isNotFound());
    }

    @Test
    void theDemoRefreshTokenExpiresOneHourAfterTheDemoStarts() throws Exception {
        Instant before = Instant.now();
        String response = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andReturn()
                .getResponse()
                .getContentAsString();
        Instant after = Instant.now();

        UUID userId = UUID.fromString(jwtService.extractUserId(JsonPath.read(response, "$.accessToken")));
        Instant expiresAt = refreshTokenRepository.findByUserId(userId).orElseThrow().getExpiresAt();

        assertFalse(expiresAt.isBefore(before.plus(1, ChronoUnit.HOURS).minusSeconds(1)));
        assertFalse(expiresAt.isAfter(after.plus(1, ChronoUnit.HOURS).plusSeconds(1)));
    }

    @Test
    void theDemoAccessTokenDoesNotOutlastTheDemoRefreshToken() throws Exception {
        String response = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String accessToken = JsonPath.read(response, "$.accessToken");

        UUID userId = UUID.fromString(jwtService.extractUserId(accessToken));
        Instant refreshExpiresAt = refreshTokenRepository.findByUserId(userId).orElseThrow().getExpiresAt();

        assertFalse(jwtService.extractExpiration(accessToken).toInstant().isAfter(refreshExpiresAt));
    }

    @Test
    void renewingADemoSessionReturnsANewAccessTokenAndKeepsTheSameRefreshToken() throws Exception {
        MockHttpServletResponse demo = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andReturn()
                .getResponse();
        Cookie demoCookie = demo.getCookie("refreshToken");
        String userId = jwtService.extractUserId(JsonPath.read(demo.getContentAsString(), "$.accessToken"));

        MockHttpServletResponse renewal = mockMvc.perform(post("/auth/refresh").with(csrf()).cookie(demoCookie))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        Cookie cookieAfterRenewal = Objects.requireNonNullElse(renewal.getCookie("refreshToken"), demoCookie);

        assertEquals(userId, jwtService.extractUserId(JsonPath.read(renewal.getContentAsString(), "$.accessToken")));
        assertEquals(demoCookie.getValue(), cookieAfterRenewal.getValue());
        mockMvc.perform(post("/auth/refresh").with(csrf()).cookie(demoCookie))
                .andExpect(status().isOk());
    }

    @Test
    void renewingADemoSessionDoesNotExtendItsExpiry() throws Exception {
        MockHttpServletResponse demo = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andReturn()
                .getResponse();
        UUID userId = UUID.fromString(jwtService.extractUserId(
                JsonPath.read(demo.getContentAsString(), "$.accessToken")));
        Instant expiresAt = refreshTokenRepository.findByUserId(userId).orElseThrow().getExpiresAt();

        mockMvc.perform(post("/auth/refresh").with(csrf()).cookie(demo.getCookie("refreshToken")))
                .andExpect(status().isOk());

        assertEquals(expiresAt, refreshTokenRepository.findByUserId(userId).orElseThrow().getExpiresAt());
    }

    @Test
    void anAccessTokenRenewedNearTheEndOfTheDemoDoesNotOutlastIt() throws Exception {
        MockHttpServletResponse demo = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andReturn()
                .getResponse();
        UUID userId = UUID.fromString(jwtService.extractUserId(
                JsonPath.read(demo.getContentAsString(), "$.accessToken")));
        RefreshTokenEntity refreshToken = refreshTokenRepository.findByUserId(userId).orElseThrow();
        Instant demoEnd = Instant.now().plus(5, ChronoUnit.MINUTES);
        refreshToken.setExpiresAt(demoEnd);
        refreshTokenRepository.saveAndFlush(refreshToken);

        String renewal = mockMvc.perform(post("/auth/refresh").with(csrf()).cookie(demo.getCookie("refreshToken")))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String accessToken = JsonPath.read(renewal, "$.accessToken");
        assertFalse(jwtService.extractExpiration(accessToken).toInstant().isAfter(demoEnd));
    }

    @Test
    void renewingADemoSessionAfterItsHourIsRejected() throws Exception {
        MockHttpServletResponse demo = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andReturn()
                .getResponse();
        Cookie demoCookie = demo.getCookie("refreshToken");
        UUID userId = UUID.fromString(jwtService.extractUserId(
                JsonPath.read(demo.getContentAsString(), "$.accessToken")));

        mockMvc.perform(post("/auth/refresh").with(csrf()).cookie(demoCookie))
                .andExpect(status().isOk());

        RefreshTokenEntity refreshToken = refreshTokenRepository.findByUserId(userId).orElseThrow();
        refreshToken.setExpiresAt(Instant.now().minusSeconds(1));
        refreshTokenRepository.saveAndFlush(refreshToken);

        mockMvc.perform(post("/auth/refresh").with(csrf()).cookie(demoCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("refresh_token_expired"));
    }

    @Test
    void renewingTheSessionOfAnErasedDemoIsRejectedAsAnInvalidRefreshToken() throws Exception {
        MockHttpServletResponse demo = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andReturn()
                .getResponse();
        UUID userId = UUID.fromString(jwtService.extractUserId(
                JsonPath.read(demo.getContentAsString(), "$.accessToken")));

        userRepository.deleteById(userId);
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(post("/auth/refresh").with(csrf()).cookie(demo.getCookie("refreshToken")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("refresh_token_invalid"));
    }

    @Test
    void loggingOutOfADemoRejectsItsAccessTokenAsAccountUnavailable() throws Exception {
        MockHttpServletResponse demo = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andReturn()
                .getResponse();
        String accessToken = JsonPath.read(demo.getContentAsString(), "$.accessToken");

        mockMvc.perform(post("/auth/logout").with(csrf()).cookie(demo.getCookie("refreshToken")))
                .andExpect(status().isNoContent());
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get("/api/space").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("account_unavailable"));
    }

    @Test
    void loggingOutOfADemoRejectsRenewingItsSession() throws Exception {
        Cookie demoCookie = mockMvc.perform(post("/auth/demo").with(csrf()))
                .andReturn()
                .getResponse()
                .getCookie("refreshToken");

        mockMvc.perform(post("/auth/logout").with(csrf()).cookie(demoCookie))
                .andExpect(status().isNoContent());
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(post("/auth/refresh").with(csrf()).cookie(demoCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("refresh_token_invalid"));
    }

    @Test
    void loggingOutOfARegularAccountKeepsItAndAllowsSigningInAgain() throws Exception {
        String credentials = "{\"email\":\"ana@example.com\",\"password\":\"password123\"}";
        mockMvc.perform(post("/auth/signup").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ana\",\"lastName\":\"Lopez\","
                                + "\"email\":\"ana@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk());
        Cookie sessionCookie = mockMvc.perform(post("/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getCookie("refreshToken");

        mockMvc.perform(post("/auth/logout").with(csrf()).cookie(sessionCookie))
                .andExpect(status().isNoContent());
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(post("/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }
}
