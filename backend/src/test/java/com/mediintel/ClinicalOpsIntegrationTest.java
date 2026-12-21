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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ClinicalOpsIntegrationTest {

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
    private StaffRepository staffRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String doc1Token;
    private String doc2Token;
    private String staffToken;
    private String pat1Token;
    private String pat2Token;
    private Long deptId;
    private Long pat1Id;
    private Long staffId;

    @BeforeEach
    void setup() throws Exception {
        Department dept = departmentRepository.findAll().stream().findFirst().orElseGet(() -> {
            Department d = new Department();
            d.setName("Diagnostics Clinical");
            d.setCode("DCLIN");
            d.setIsActive(true);
            return departmentRepository.save(d);
        });
        deptId = dept.getId();

        User d1User = ensureUser("doc1-clin@mediintel.local", "Dr Clin 1", Role.DOCTOR);
        if (doctorRepository.findByUserId(d1User.getId()).isEmpty()) {
            Doctor d1 = new Doctor();
            d1.setUser(d1User);
            d1.setDepartment(dept);
            d1.setDoctorCode("DOC-CLN-001");
            d1.setLicenseNumber("LIC-CLN-001");
            d1.setSpecialization("Medicine");
            d1.setQualifications("MBBS");
            d1.setConsultationFee(BigDecimal.valueOf(500));
            doctorRepository.save(d1);
        }

        User d2User = ensureUser("doc2-clin@mediintel.local", "Dr Clin 2", Role.DOCTOR);
        if (doctorRepository.findByUserId(d2User.getId()).isEmpty()) {
            Doctor d2 = new Doctor();
            d2.setUser(d2User);
            d2.setDepartment(dept);
            d2.setDoctorCode("DOC-CLN-002");
            d2.setLicenseNumber("LIC-CLN-002");
            d2.setSpecialization("Cardiology");
            d2.setQualifications("MBBS");
            d2.setConsultationFee(BigDecimal.valueOf(700));
            doctorRepository.save(d2);
        }

        User sUser = ensureUser("staff-clin@mediintel.local", "Lab Tech Clin", Role.STAFF);
        Staff staff = staffRepository.findByUserId(sUser.getId()).orElseGet(() -> {
            Staff s = new Staff();
            s.setUser(sUser);
            s.setDepartment(dept);
            s.setStaffCode("STF-CLN-001");
            s.setStaffType(StaffType.LAB_TECHNICIAN);
            s.setShift(WorkShift.MORNING);
            return staffRepository.save(s);
        });
        staffId = staff.getId();

        pat1Id = ensurePatient("pat1-clin@mediintel.local", "Pat Clin 1", "PAT-CLN-001");
        ensurePatient("pat2-clin@mediintel.local", "Pat Clin 2", "PAT-CLN-002");

        doc1Token = login("doc1-clin@mediintel.local", "Password@123");
        doc2Token = login("doc2-clin@mediintel.local", "Password@123");
        staffToken = login("staff-clin@mediintel.local", "Password@123");
        pat1Token = login("pat1-clin@mediintel.local", "Password@123");
        pat2Token = login("pat2-clin@mediintel.local", "Password@123");
    }

    @Test
    void diagnosticsWorkflowAndPatientIsolation() throws Exception {
        String orderJson = """
                {
                  "patientId": %d,
                  "testName": "Complete Blood Count",
                  "testCategory": "Hematology",
                  "priority": "URGENT",
                  "cost": 450.00
                }
                """.formatted(pat1Id);

        MvcResult orderRes = mockMvc.perform(post("/api/diagnostics/tests")
                        .header("Authorization", "Bearer " + doc1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("ORDERED"))
                .andReturn();
        long testId = objectMapper.readTree(orderRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(patch("/api/diagnostics/tests/" + testId + "/assign")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"staffId\":" + staffId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assignedStaffId").value(staffId));

        String reportJson = """
                {
                  "reportTitle": "CBC Report",
                  "resultSummary": "WBC slightly elevated",
                  "findings": "WBC: 12,400 /uL",
                  "referenceRange": "4,000 - 11,000 /uL",
                  "isAbnormal": true
                }
                """;
        mockMvc.perform(post("/api/diagnostics/tests/" + testId + "/report")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reportJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.isAbnormal").value(true));

        // Patient 1 and ordering Doctor 1 can view report; Patient 2 and non-ordering Doctor 2 get 403
        mockMvc.perform(get("/api/diagnostics/tests/" + testId + "/report")
                        .header("Authorization", "Bearer " + pat1Token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/diagnostics/tests/" + testId + "/report")
                        .header("Authorization", "Bearer " + doc1Token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/diagnostics/tests/" + testId + "/report")
                        .header("Authorization", "Bearer " + pat2Token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/diagnostics/tests/" + testId + "/report")
                        .header("Authorization", "Bearer " + doc2Token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/diagnostics/tests")
                        .header("Authorization", "Bearer " + doc2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0));
    }

    @Test
    void equipmentAllocationConflictAndReturn() throws Exception {
        String createEq = """
                {
                  "assetCode": "EQP-CLN-01",
                  "name": "Portable ECG",
                  "category": "Diagnostics",
                  "departmentId": %d
                }
                """.formatted(deptId);

        MvcResult eqRes = mockMvc.perform(post("/api/equipment")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createEq))
                .andExpect(status().isCreated())
                .andReturn();
        long eqId = objectMapper.readTree(eqRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/equipment/" + eqId + "/allocate")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":" + pat1Id + ",\"purpose\":\"Ward ECG\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        // Conflicting second allocation fails with 409 Conflict
        mockMvc.perform(post("/api/equipment/" + eqId + "/allocate")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"purpose\":\"Double book\"}"))
                .andExpect(status().isConflict());

        // Return equipment frees it
        mockMvc.perform(post("/api/equipment/" + eqId + "/return")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RETURNED"));
    }

    @Test
    void inventoryStockTransactionsAndLowStockDetection() throws Exception {
        String itemJson = """
                {
                  "sku": "SKU-CLN-01",
                  "name": "Surgical Masks",
                  "category": "CONSUMABLE",
                  "quantityAvailable": 25,
                  "unit": "BOXES",
                  "minStockLevel": 20,
                  "unitPrice": 150.00
                }
                """;
        MvcResult itemRes = mockMvc.perform(post("/api/inventory")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.lowStock").value(false))
                .andReturn();
        long itemId = objectMapper.readTree(itemRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Deduct 10 -> quantity=15 <= minStockLevel(20) -> lowStock alert!
        mockMvc.perform(post("/api/inventory/" + itemId + "/transactions")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"transactionType\":\"STOCK_OUT\",\"quantity\":10,\"referenceNote\":\"OPD dispatch\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.newQuantity").value(15));

        mockMvc.perform(get("/api/inventory/low-stock")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.sku=='SKU-CLN-01')].lowStock").value(true));

        // Deducting more than available (20 > 15) rejected with 400
        mockMvc.perform(post("/api/inventory/" + itemId + "/transactions")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"transactionType\":\"STOCK_OUT\",\"quantity\":20}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void medicalRecordsDoctorWriteAndStrictPrivacy() throws Exception {
        String recordJson = """
                {
                  "patientId": %d,
                  "symptoms": "Fever and cough",
                  "diagnosis": "Upper Respiratory Infection",
                  "treatmentPlan": "Rest and hydration",
                  "vitalsSummary": "Temp 100.4F",
                  "prescriptions": [
                    {
                      "medicationName": "Paracetamol",
                      "dosage": "500 mg",
                      "frequency": "Twice daily",
                      "durationDays": 3
                    }
                  ]
                }
                """.formatted(pat1Id);

        // Staff cannot create or view medical records -> 403
        mockMvc.perform(post("/api/medical-records")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recordJson))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/medical-records")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());

        // Doctor 1 creates record + prescription
        MvcResult recRes = mockMvc.perform(post("/api/medical-records")
                        .header("Authorization", "Bearer " + doc1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recordJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.prescriptions.length()").value(1))
                .andReturn();
        long recId = objectMapper.readTree(recRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Doctor 2 cannot view or modify Doctor 1's record -> 403 & empty list
        mockMvc.perform(get("/api/medical-records/" + recId)
                        .header("Authorization", "Bearer " + doc2Token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/medical-records")
                        .header("Authorization", "Bearer " + doc2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0));
        mockMvc.perform(put("/api/medical-records/" + recId)
                        .header("Authorization", "Bearer " + doc2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"diagnosis\":\"Altered\"}"))
                .andExpect(status().isForbidden());

        // Patient 1 can view own record; Patient 2 gets 403
        mockMvc.perform(get("/api/medical-records/" + recId)
                        .header("Authorization", "Bearer " + pat1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.diagnosis").value("Upper Respiratory Infection"));
        mockMvc.perform(get("/api/medical-records/" + recId)
                        .header("Authorization", "Bearer " + pat2Token))
                .andExpect(status().isForbidden());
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
            p.setAge(30);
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
