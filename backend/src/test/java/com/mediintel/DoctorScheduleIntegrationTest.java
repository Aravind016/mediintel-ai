package com.mediintel;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediintel.entity.*;
import com.mediintel.repository.DepartmentRepository;
import com.mediintel.repository.DoctorRepository;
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

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DoctorScheduleIntegrationTest {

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
    private PasswordEncoder passwordEncoder;

    private Long doctorId;
    private String doctorToken;
    private String patientToken;

    @BeforeEach
    void setup() throws Exception {
        Department dept = departmentRepository.findAll().stream().findFirst().orElseGet(() -> {
            Department d = new Department();
            d.setName("Schedule Dept");
            d.setCode("SCHD");
            d.setIsActive(true);
            return departmentRepository.save(d);
        });

        User docUser = userRepository.findByEmailIgnoreCase("doc-sch@mediintel.local").orElseGet(() -> {
            User u = new User();
            u.setFullName("Dr. Schedule");
            u.setEmail("doc-sch@mediintel.local");
            u.setPasswordHash(passwordEncoder.encode("Password@123"));
            u.setRole(Role.DOCTOR);
            u.setStatus(UserStatus.ACTIVE);
            u.setTokenVersion(0);
            return userRepository.save(u);
        });

        Doctor doctor = doctorRepository.findByUserId(docUser.getId()).orElseGet(() -> {
            Doctor doc = new Doctor();
            doc.setUser(docUser);
            doc.setDepartment(dept);
            doc.setDoctorCode("DOC-SCH-001");
            doc.setLicenseNumber("LIC-SCH-001");
            doc.setSpecialization("General");
            doc.setQualifications("MBBS");
            doc.setConsultationFee(BigDecimal.valueOf(500));
            doc.setIsAvailable(true);
            doc.setMaxDailyAppointments(20);
            return doctorRepository.save(doc);
        });
        doctorId = doctor.getId();
        doctorToken = login("doc-sch@mediintel.local", "Password@123");

        if (!userRepository.existsByEmailIgnoreCase("pat-sch@mediintel.local")) {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\"Pat Sch\",\"email\":\"pat-sch@mediintel.local\",\"password\":\"Password@123\",\"gender\":\"FEMALE\"}"))
                    .andExpect(status().isCreated());
        }
        patientToken = login("pat-sch@mediintel.local", "Password@123");
    }

    @Test
    void scheduleOverlapPreventionSlotsAndLeaveHandling() throws Exception {
        String createMonday = """
                {
                  "doctorId": %d,
                  "dayOfWeek": "MONDAY",
                  "startTime": "09:00:00",
                  "endTime": "11:00:00",
                  "slotDurationMinutes": 30
                }
                """.formatted(doctorId);

        mockMvc.perform(post("/api/doctor-schedules")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createMonday))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.slotDurationMinutes").value(30));

        // Overlapping Monday shift must fail with 409 Conflict
        String overlappingMonday = """
                {
                  "doctorId": %d,
                  "dayOfWeek": "MONDAY",
                  "startTime": "10:30:00",
                  "endTime": "12:30:00",
                  "slotDurationMinutes": 30
                }
                """.formatted(doctorId);

        mockMvc.perform(post("/api/doctor-schedules")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overlappingMonday))
                .andExpect(status().isConflict());

        // Patient cannot create schedule -> 403
        mockMvc.perform(post("/api/doctor-schedules")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createMonday))
                .andExpect(status().isForbidden());

        // Slots for next Monday -> 4 slots of 30 minutes (09:00, 09:30, 10:00, 10:30)
        LocalDate nextMonday = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        mockMvc.perform(get("/api/doctor-schedules/doctor/" + doctorId + "/slots")
                        .header("Authorization", "Bearer " + patientToken)
                        .param("date", nextMonday.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.onLeave").value(false))
                .andExpect(jsonPath("$.data.slots.length()").value(4));

        // Add approved leave on nextMonday -> slots become empty & onLeave=true
        String leaveJson = """
                {
                  "doctorId": %d,
                  "leaveDate": "%s",
                  "reason": "Medical seminar"
                }
                """.formatted(doctorId, nextMonday);
        MvcResult leaveRes = mockMvc.perform(post("/api/doctor-schedules/leaves")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leaveJson))
                .andExpect(status().isCreated())
                .andReturn();
        long leaveId = objectMapper.readTree(leaveRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(get("/api/doctor-schedules/doctor/" + doctorId + "/slots")
                        .header("Authorization", "Bearer " + patientToken)
                        .param("date", nextMonday.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.onLeave").value(true))
                .andExpect(jsonPath("$.data.slots.length()").value(0));

        // Cancel leave -> 4 slots restored
        mockMvc.perform(patch("/api/doctor-schedules/leaves/" + leaveId + "/cancel")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        mockMvc.perform(get("/api/doctor-schedules/doctor/" + doctorId + "/slots")
                        .header("Authorization", "Bearer " + patientToken)
                        .param("date", nextMonday.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.onLeave").value(false))
                .andExpect(jsonPath("$.data.slots.length()").value(4));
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
