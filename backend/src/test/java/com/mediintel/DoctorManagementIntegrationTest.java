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
class DoctorManagementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken;

    @BeforeEach
    void setup() throws Exception {
        if (!userRepository.existsByEmailIgnoreCase("admin-dm@mediintel.local")) {
            User admin = new User();
            admin.setFullName("DM Admin");
            admin.setEmail("admin-dm@mediintel.local");
            admin.setPasswordHash(passwordEncoder.encode("Password@123"));
            admin.setRole(Role.ADMIN);
            admin.setStatus(UserStatus.ACTIVE);
            admin.setTokenVersion(0);
            userRepository.save(admin);
        }
        adminToken = login("admin-dm@mediintel.local", "Password@123");
    }

    @Test
    void departmentDoctorCrudSearchAvailabilityAndRbacFlow() throws Exception {
        String deptJson = """
                {
                  "name": "Neurology",
                  "code": "NEUR",
                  "description": "Brain and nervous system care"
                }
                """;
        MvcResult deptRes = mockMvc.perform(post("/api/departments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(deptJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.code").value("NEUR"))
                .andReturn();
        long deptId = objectMapper.readTree(deptRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Duplicate department code rejected
        mockMvc.perform(post("/api/departments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(deptJson))
                .andExpect(status().isConflict());

        // Admin registers Doctor 1
        String doc1Json = """
                {
                  "fullName": "Dr. Maya Krishnan",
                  "email": "maya.dm@mediintel.local",
                  "password": "Password@123",
                  "phone": "+91-9777777771",
                  "departmentId": %d,
                  "licenseNumber": "LIC-NEUR-9001",
                  "specialization": "Clinical Neurology",
                  "qualifications": "MBBS, DM (Neurology)",
                  "experienceYears": 11,
                  "consultationFee": 1500.00,
                  "maxDailyAppointments": 14
                }
                """.formatted(deptId);
        MvcResult doc1Res = mockMvc.perform(post("/api/doctors")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(doc1Json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.doctorCode").isNotEmpty())
                .andExpect(jsonPath("$.data.departmentName").value("Neurology"))
                .andReturn();
        long doc1Id = objectMapper.readTree(doc1Res.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Duplicate license rejected
        String dupLicJson = """
                {
                  "fullName": "Dr. Clone",
                  "email": "clone.dm@mediintel.local",
                  "password": "Password@123",
                  "departmentId": %d,
                  "licenseNumber": "LIC-NEUR-9001",
                  "specialization": "Neurology",
                  "qualifications": "MBBS",
                  "consultationFee": 800.00
                }
                """.formatted(deptId);
        mockMvc.perform(post("/api/doctors")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dupLicJson))
                .andExpect(status().isConflict());

        // Register a second doctor for cross-doctor RBAC test
        String doc2Json = """
                {
                  "fullName": "Dr. Tarun Bose",
                  "email": "tarun.dm@mediintel.local",
                  "password": "Password@123",
                  "departmentId": %d,
                  "licenseNumber": "LIC-NEUR-9002",
                  "specialization": "Neurophysiology",
                  "qualifications": "MBBS, MD",
                  "consultationFee": 1100.00
                }
                """.formatted(deptId);
        mockMvc.perform(post("/api/doctors")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(doc2Json))
                .andExpect(status().isCreated());

        // Patient can browse doctors & departments, but cannot create them
        MvcResult patReg = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Pat DM\",\"email\":\"pat.dm@mediintel.local\",\"password\":\"Password@123\",\"gender\":\"MALE\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String patToken = objectMapper.readTree(patReg.getResponse().getContentAsString())
                .path("data").path("token").asText();

        mockMvc.perform(get("/api/doctors")
                        .header("Authorization", "Bearer " + patToken)
                        .param("departmentId", String.valueOf(deptId))
                        .param("search", "Maya"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));

        mockMvc.perform(post("/api/doctors")
                        .header("Authorization", "Bearer " + patToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(doc1Json))
                .andExpect(status().isForbidden());

        // Doctor 1 can toggle own availability & view own workload
        String doc1Token = login("maya.dm@mediintel.local", "Password@123");
        mockMvc.perform(patch("/api/doctors/" + doc1Id + "/availability")
                        .header("Authorization", "Bearer " + doc1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isAvailable\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isAvailable").value(false));

        mockMvc.perform(get("/api/doctors/" + doc1Id + "/workload")
                        .header("Authorization", "Bearer " + doc1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maxDailyAppointments").value(14));

        // Doctor 2 cannot modify Doctor 1's availability or view Doctor 1's workload -> 403
        String doc2Token = login("tarun.dm@mediintel.local", "Password@123");
        mockMvc.perform(patch("/api/doctors/" + doc1Id + "/availability")
                        .header("Authorization", "Bearer " + doc2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isAvailable\":true}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/doctors/" + doc1Id + "/workload")
                        .header("Authorization", "Bearer " + doc2Token))
                .andExpect(status().isForbidden());
    }

    private String login(String email, String password) throws Exception {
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
