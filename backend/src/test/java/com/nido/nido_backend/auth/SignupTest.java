package com.nido.nido_backend.auth;

import com.nido.nido_backend.user.UserRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.config.import=optional:file:.env[.properties]")
@AutoConfigureMockMvc
@Transactional
class SignupTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Nested
    @ActiveProfiles("production")
    class InProduction {

        @Test
        void signupInProductionIsRejectedAndCreatesNoAccount() throws Exception {
            mockMvc.perform(post("/auth/signup").with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"firstName\":\"Ana\",\"lastName\":\"Lopez\","
                                    + "\"email\":\"signup-production@nido.test\",\"password\":\"password123\"}"))
                    .andExpect(status().isNotFound());

            assertTrue(userRepository.findByEmail("signup-production@nido.test").isEmpty());
        }
    }

    @Nested
    class WithNoActiveProfile {

        @Test
        void signupWithNoActiveProfileIsRejectedAndCreatesNoAccount() throws Exception {
            mockMvc.perform(post("/auth/signup").with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"firstName\":\"Ana\",\"lastName\":\"Lopez\","
                                    + "\"email\":\"signup-no-profile@nido.test\",\"password\":\"password123\"}"))
                    .andExpect(status().isNotFound());

            assertTrue(userRepository.findByEmail("signup-no-profile@nido.test").isEmpty());
        }
    }

    @Nested
    @ActiveProfiles("dev")
    class InDevelopment {

        @Test
        void signupInDevelopmentCreatesAnAccountThatCanLogInAndReturnsNoUserData() throws Exception {
            mockMvc.perform(post("/auth/signup").with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"firstName\":\"Ana\",\"lastName\":\"Lopez\","
                                    + "\"email\":\"signup-development@nido.test\",\"password\":\"password123\"}"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(""));

            mockMvc.perform(post("/auth/login").with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"signup-development@nido.test\",\"password\":\"password123\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").isNotEmpty());
        }
    }
}
