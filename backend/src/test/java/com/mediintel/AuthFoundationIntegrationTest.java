package com.mediintel;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediintel.entity.Role;
import com.mediintel.entity.User;
import com.mediintel.entity.UserStatus;
import com.mediintel.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthFoundationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void ensureAdminSeeded() {
        if (!userRepository.existsByEmailIgnoreCase("admin-test@mediintel.local")) {
            User admin = new User();
            admin.setFullName("Test Admin");
            admin.setEmail("admin-test@mediintel.local");
            admin.setPasswordHash(passwordEncoder.encode("Password@123"));
            admin.setRole(Role.ADMIN);
            admin.setStatus(UserStatus.ACTIVE);
            admin.setTokenVersion(0);
            userRepository.save(admin);
        }
    }

    @Test
    void registerLoginMeLogoutAndRbacFlow() throws Exception {
        String registerJson = """
                {
                  "fullName": "Riya Sharma",
                  "email": "riya.test@mediintel.local",
                  "password": "Password@123",
                  "phone": "+91-9876543210",
                  "gender": "FEMALE",
                  "age": 29,
                  "bloodGroup": "O+"
                }
                """;

        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.user.role").value("PATIENT"))
                .andExpect(jsonPath("$.data.user.patientCode").isNotEmpty())
                .andReturn();

        JsonNode regNode = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String patientToken = regNode.path("data").path("token").asText();
        assertThat(patientToken).isNotBlank();

        // Duplicate registration must fail with 409 Conflict
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));

        // /api/auth/me succeeds with valid token
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("riya.test@mediintel.local"))
                .andExpect(jsonPath("$.data.role").value("PATIENT"));

        // PATIENT cannot access ADMIN endpoint -> 403 Forbidden
        mockMvc.perform(get("/api/auth/admin-check")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        // Logout invalidates token via token_version
        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Old token is now rejected -> 401 Unauthorized
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isUnauthorized());

        // Login as ADMIN succeeds and accesses /api/auth/admin-check
        String adminLoginJson = """
                {
                  "email": "admin-test@mediintel.local",
                  "password": "Password@123"
                }
                """;
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adminLoginJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.role").value("ADMIN"))
                .andReturn();

        String adminToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .path("data").path("token").asText();

        mockMvc.perform(get("/api/auth/admin-check")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("AUTHORIZED"));
    }

    @Test
    void validationAndBadCredentialsAreRejectedCleanly() throws Exception {
        String invalidRegister = """
                {
                  "fullName": "A",
                  "email": "not-an-email",
                  "password": "123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRegister))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.email").exists())
                .andExpect(jsonPath("$.data.password").exists());

        String badLogin = """
                {
                  "email": "admin-test@mediintel.local",
                  "password": "WrongPassword!"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badLogin))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }
}
