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
class PatientManagementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String staffToken;
    private String doctorToken;

    @BeforeEach
    void setup() throws Exception {
        ensureUser("staff-pm@mediintel.local", "Nurse PM", Role.STAFF);
        ensureUser("doctor-pm@mediintel.local", "Doctor PM", Role.DOCTOR);
        staffToken = login("staff-pm@mediintel.local", "Password@123");
        doctorToken = login("doctor-pm@mediintel.local", "Password@123");
    }

    @Test
    void staffRegistersAndSearchesPatientsWhileDoctorIsReadOnly() throws Exception {
        String createPatientJson = """
                {
                  "fullName": "Mohan Kumar",
                  "email": "mohan.pm@mediintel.local",
                  "password": "Password@123",
                  "phone": "+91-9555555555",
                  "gender": "MALE",
                  "age": 45,
                  "bloodGroup": "A+",
                  "address": "10 Residency Road",
                  "emergencyContactName": "Latha Kumar",
                  "emergencyContactPhone": "+91-9555555556",
                  "allergies": "Dust",
                  "chronicConditions": "Pre-diabetes",
                  "medicalHistorySummary": "Routine annual physical"
                }
                """;

        MvcResult created = mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPatientJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.patientCode").isNotEmpty())
                .andExpect(jsonPath("$.data.bloodGroup").value("A+"))
                .andReturn();

        long patientId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Duplicate email rejected
        mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPatientJson))
                .andExpect(status().isConflict());

        // Doctor can search & filter
        mockMvc.perform(get("/api/patients")
                        .header("Authorization", "Bearer " + doctorToken)
                        .param("bloodGroup", "A+")
                        .param("search", "Mohan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].fullName").value("Mohan Kumar"));

        // Doctor cannot register or overwrite administrative patient record -> 403
        mockMvc.perform(post("/api/patients")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPatientJson))
                .andExpect(status().isForbidden());

        // Staff updates patient record
        String updateJson = """
                {
                  "fullName": "Mohan Kumar R",
                  "phone": "+91-9555555559",
                  "gender": "MALE",
                  "age": 46,
                  "bloodGroup": "A+",
                  "address": "12 MG Road",
                  "emergencyContactName": "Latha Kumar",
                  "emergencyContactPhone": "+91-9555555556",
                  "allergies": "Dust, Pollen",
                  "chronicConditions": "Pre-diabetes",
                  "medicalHistorySummary": "Updated medical summary"
                }
                """;
        mockMvc.perform(put("/api/patients/" + patientId)
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Mohan Kumar R"))
                .andExpect(jsonPath("$.data.age").value(46));
    }

    @Test
    void patientCanOnlyViewAndUpdateOwnProfile() throws Exception {
        String p1Json = """
                {
                  "fullName": "Patient One",
                  "email": "p1.pm@mediintel.local",
                  "password": "Password@123",
                  "gender": "FEMALE",
                  "age": 31,
                  "bloodGroup": "B+"
                }
                """;
        MvcResult p1Res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(p1Json))
                .andExpect(status().isCreated())
                .andReturn();
        String p1Token = objectMapper.readTree(p1Res.getResponse().getContentAsString())
                .path("data").path("token").asText();

        String p2Json = """
                {
                  "fullName": "Patient Two",
                  "email": "p2.pm@mediintel.local",
                  "password": "Password@123",
                  "gender": "MALE",
                  "age": 35,
                  "bloodGroup": "O+"
                }
                """;
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(p2Json))
                .andExpect(status().isCreated());
        String p2Token = login("p2.pm@mediintel.local", "Password@123");

        MvcResult p2Profile = mockMvc.perform(get("/api/patients/me")
                        .header("Authorization", "Bearer " + p2Token))
                .andExpect(status().isOk())
                .andReturn();
        long p2PatientId = objectMapper.readTree(p2Profile.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Patient 1 cannot list all patients -> 403
        mockMvc.perform(get("/api/patients")
                        .header("Authorization", "Bearer " + p1Token))
                .andExpect(status().isForbidden());

        // Patient 1 cannot view Patient 2's profile -> 403
        mockMvc.perform(get("/api/patients/" + p2PatientId)
                        .header("Authorization", "Bearer " + p1Token))
                .andExpect(status().isForbidden());

        // Patient 1 can view and update own profile
        mockMvc.perform(put("/api/patients/me")
                        .header("Authorization", "Bearer " + p1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Patient One Updated\",\"phone\":\"+91-9666666666\",\"gender\":\"FEMALE\",\"age\":32,\"bloodGroup\":\"B+\",\"address\":\"Chennai\",\"allergies\":\"None\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Patient One Updated"))
                .andExpect(jsonPath("$.data.age").value(32));
    }

    private void ensureUser(String email, String name, Role role) {
        if (!userRepository.existsByEmailIgnoreCase(email)) {
            User u = new User();
            u.setFullName(name);
            u.setEmail(email);
            u.setPasswordHash(passwordEncoder.encode("Password@123"));
            u.setRole(role);
            u.setStatus(UserStatus.ACTIVE);
            u.setTokenVersion(0);
            userRepository.save(u);
        }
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
