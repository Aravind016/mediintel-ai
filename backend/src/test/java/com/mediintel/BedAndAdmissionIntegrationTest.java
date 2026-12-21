package com.mediintel;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediintel.entity.*;
import com.mediintel.repository.*;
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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BedAndAdmissionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken;
    private String staffToken;
    private String pat1Token;
    private Long doctorId;
    private Long pat1Id;
    private Long pat2Id;
    private Long pat3Id;

    @BeforeEach
    void setup() throws Exception {
        ensureUser("admin-bed@mediintel.local", "Admin Bed", Role.ADMIN);
        ensureUser("staff-bed@mediintel.local", "Nurse Bed", Role.STAFF);
        adminToken = login("admin-bed@mediintel.local", "Password@123");
        staffToken = login("staff-bed@mediintel.local", "Password@123");

        Department dept = departmentRepository.findAll().stream().findFirst().orElseGet(() -> {
            Department d = new Department();
            d.setName("Critical Care");
            d.setCode("CRIT");
            d.setIsActive(true);
            return departmentRepository.save(d);
        });

        User docUser = ensureUser("doc-bed@mediintel.local", "Dr. Bed", Role.DOCTOR);
        Doctor doc = doctorRepository.findByUserId(docUser.getId()).orElseGet(() -> {
            Doctor d = new Doctor();
            d.setUser(docUser);
            d.setDepartment(dept);
            d.setDoctorCode("DOC-BED-001");
            d.setLicenseNumber("LIC-BED-001");
            d.setSpecialization("Critical Care");
            d.setQualifications("MBBS, MD");
            d.setConsultationFee(BigDecimal.valueOf(1000));
            d.setIsAvailable(true);
            d.setMaxDailyAppointments(20);
            return doctorRepository.save(d);
        });
        doctorId = doc.getId();

        pat1Id = ensurePatient("pat1-bed@mediintel.local", "Pat Bed One", "PAT-BED-001");
        pat2Id = ensurePatient("pat2-bed@mediintel.local", "Pat Bed Two", "PAT-BED-002");
        pat3Id = ensurePatient("pat3-bed@mediintel.local", "Pat Bed Three", "PAT-BED-003");
        pat1Token = login("pat1-bed@mediintel.local", "Password@123");
    }

    @Test
    void admissionBedLockingDischargeAndConcurrentAllocationPrevention() throws Exception {
        // Admin creates ward & 2 beds
        MvcResult wardRes = mockMvc.perform(post("/api/wards")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test ICU Ward\",\"wardType\":\"ICU\",\"floorNumber\":3,\"totalCapacity\":2,\"dailyRate\":5000}"))
                .andExpect(status().isCreated())
                .andReturn();
        long wardId = objectMapper.readTree(wardRes.getResponse().getContentAsString())
                .path("data").path("wardId").asLong();

        MvcResult b1Res = mockMvc.perform(post("/api/beds")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wardId\":" + wardId + ",\"bedNumber\":\"T-ICU-01\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long bed1Id = objectMapper.readTree(b1Res.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        MvcResult b2Res = mockMvc.perform(post("/api/beds")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wardId\":" + wardId + ",\"bedNumber\":\"T-ICU-02\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long bed2Id = objectMapper.readTree(b2Res.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Patient cannot admit -> 403
        String admitPat1 = """
                {
                  "patientId": %d,
                  "admittingDoctorId": %d,
                  "wardId": %d,
                  "bedId": %d,
                  "severity": "CRITICAL",
                  "reason": "Acute respiratory distress"
                }
                """.formatted(pat1Id, doctorId, wardId, bed1Id);
        mockMvc.perform(post("/api/admissions")
                        .header("Authorization", "Bearer " + pat1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(admitPat1))
                .andExpect(status().isForbidden());

        // Staff admits Patient 1 to bed1 -> OCCUPIED
        MvcResult adm1Res = mockMvc.perform(post("/api/admissions")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(admitPat1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("ADMITTED"))
                .andExpect(jsonPath("$.data.bedNumber").value("T-ICU-01"))
                .andReturn();
        long adm1Id = objectMapper.readTree(adm1Res.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Second patient requesting occupied bed1 must fail with 409 Conflict
        String admitPat2OnBed1 = """
                {
                  "patientId": %d,
                  "admittingDoctorId": %d,
                  "wardId": %d,
                  "bedId": %d,
                  "severity": "HIGH",
                  "reason": "Cardiac monitoring"
                }
                """.formatted(pat2Id, doctorId, wardId, bed1Id);
        mockMvc.perform(post("/api/admissions")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(admitPat2OnBed1))
                .andExpect(status().isConflict());

        // Concurrent admission race for bed2 by pat2 and pat3 -> exactly ONE succeeds, ONE fails!
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch startGate = new CountDownLatch(1);
        Callable<Integer> reqPat2 = () -> {
            startGate.await();
            String body = "{\"patientId\":" + pat2Id + ",\"admittingDoctorId\":" + doctorId + ",\"wardId\":" + wardId + ",\"bedId\":" + bed2Id + ",\"severity\":\"HIGH\",\"reason\":\"Concurrent 1\"}";
            return mockMvc.perform(post("/api/admissions")
                            .header("Authorization", "Bearer " + staffToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andReturn().getResponse().getStatus();
        };
        Callable<Integer> reqPat3 = () -> {
            startGate.await();
            String body = "{\"patientId\":" + pat3Id + ",\"admittingDoctorId\":" + doctorId + ",\"wardId\":" + wardId + ",\"bedId\":" + bed2Id + ",\"severity\":\"CRITICAL\",\"reason\":\"Concurrent 2\"}";
            return mockMvc.perform(post("/api/admissions")
                            .header("Authorization", "Bearer " + staffToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andReturn().getResponse().getStatus();
        };

        Future<Integer> f1 = pool.submit(reqPat2);
        Future<Integer> f2 = pool.submit(reqPat3);
        startGate.countDown();
        List<Integer> statuses = new ArrayList<>();
        statuses.add(f1.get(15, TimeUnit.SECONDS));
        statuses.add(f2.get(15, TimeUnit.SECONDS));
        pool.shutdown();

        assertThat(statuses.stream().filter(s -> s == 201).count()).isEqualTo(1L);
        assertThat(statuses.stream().filter(s -> s == 409).count()).isEqualTo(1L);

        // Ward availability now shows 0 available and shortageAlert=true
        mockMvc.perform(get("/api/beds/availability")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.wardName=='Test ICU Ward')].availableBeds").value(0))
                .andExpect(jsonPath("$.data[?(@.wardName=='Test ICU Ward')].shortageAlert").value(true));

        // Discharge Patient 1 -> frees bed1 back to AVAILABLE
        mockMvc.perform(post("/api/admissions/" + adm1Id + "/discharge")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dischargeSummary\":\"Recovered and stable\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISCHARGED"));

        mockMvc.perform(get("/api/beds")
                        .header("Authorization", "Bearer " + staffToken)
                        .param("wardId", String.valueOf(wardId))
                        .param("status", "AVAILABLE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].bedNumber").value("T-ICU-01"));
    }

    private User ensureUser(String email, String name, Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User u = new User();
            u.setFullName(name);
            u.setEmail(email);
            u.setPasswordHash(passwordEncoder.encode("Password@123"));
            u.setRole(role);
            u.setStatus(UserStatus.ACTIVE);
            u.setTokenVersion(0);
            return userRepository.save(u);
        });
    }

    private Long ensurePatient(String email, String name, String code) {
        User u = ensureUser(email, name, Role.PATIENT);
        return patientRepository.findByUserId(u.getId()).orElseGet(() -> {
            Patient p = new Patient();
            p.setUser(u);
            p.setPatientCode(code);
            p.setGender(Gender.MALE);
            p.setAge(40);
            return patientRepository.save(p);
        }).getId();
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
