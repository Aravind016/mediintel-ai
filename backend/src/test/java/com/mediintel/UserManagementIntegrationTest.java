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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserManagementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken;
    private Long adminId;

    @BeforeEach
    void setup() throws Exception {
        User admin = userRepository.findByEmailIgnoreCase("admin-um@mediintel.local").orElseGet(() -> {
            User u = new User();
            u.setFullName("UM Admin");
            u.setEmail("admin-um@mediintel.local");
            u.setPasswordHash(passwordEncoder.encode("Password@123"));
            u.setRole(Role.ADMIN);
            u.setStatus(UserStatus.ACTIVE);
            u.setTokenVersion(0);
            return userRepository.save(u);
        });
        adminId = admin.getId();
        adminToken = loginAndGetToken("admin-um@mediintel.local", "Password@123");
    }

    @Test
    void adminCrudFilterStatusAndRbacEnforcement() throws Exception {
        String createStaffJson = """
                {
                  "fullName": "Kiran Lab Tech",
                  "email": "kiran.um@mediintel.local",
                  "password": "Password@123",
                  "phone": "+91-9111111111",
                  "role": "STAFF"
                }
                """;

        MvcResult createRes = mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createStaffJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.role").value("STAFF"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andReturn();

        long staffId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Duplicate email must fail with 409
        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createStaffJson))
                .andExpect(status().isConflict());

        // Filter & search
        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("role", "STAFF")
                        .param("search", "kiran"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].email").value("kiran.um@mediintel.local"));

        // STAFF cannot access admin user list or create users -> 403
        String staffToken = loginAndGetToken("kiran.um@mediintel.local", "Password@123");
        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createStaffJson))
                .andExpect(status().isForbidden());

        // Admin updates user details
        String updateJson = """
                {
                  "fullName": "Kiran Lab Senior",
                  "phone": "+91-9222222222",
                  "role": "STAFF",
                  "status": "ACTIVE"
                }
                """;
        mockMvc.perform(put("/api/users/" + staffId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Kiran Lab Senior"));

        // Admin deactivates user -> existing staffToken immediately rejected (401)
        mockMvc.perform(patch("/api/users/" + staffId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isUnauthorized());

        // Admin cannot deactivate own account -> 400
        mockMvc.perform(patch("/api/users/" + adminId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void userCanUpdateOwnProfileAndChangePassword() throws Exception {
        String createBillingJson = """
                {
                  "fullName": "Nisha Billing",
                  "email": "nisha.um@mediintel.local",
                  "password": "Password@123",
                  "phone": "+91-9333333333",
                  "role": "BILLING"
                }
                """;
        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBillingJson))
                .andExpect(status().isCreated());

        String billingToken = loginAndGetToken("nisha.um@mediintel.local", "Password@123");

        // Update own profile
        mockMvc.perform(put("/api/users/me")
                        .header("Authorization", "Bearer " + billingToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Nisha Billing Lead\",\"phone\":\"+91-9444444444\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Nisha Billing Lead"));

        // Wrong current password rejected
        mockMvc.perform(patch("/api/users/me/password")
                        .header("Authorization", "Bearer " + billingToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"WrongPass123\",\"newPassword\":\"NewPassword@456\"}"))
                .andExpect(status().isBadRequest());

        // Valid password change succeeds & invalidates old token
        mockMvc.perform(patch("/api/users/me/password")
                        .header("Authorization", "Bearer " + billingToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Password@123\",\"newPassword\":\"NewPassword@456\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + billingToken))
                .andExpect(status().isUnauthorized());

        // Login with new password works
        String newToken = loginAndGetToken("nisha.um@mediintel.local", "NewPassword@456");
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + newToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("nisha.um@mediintel.local"));
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(new LoginPayload(email, password));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("token").asText();
    }

    private record LoginPayload(String email, String password) {
    }
}
