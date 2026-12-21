package com.mediintel;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediintel.entity.*;
import com.mediintel.repository.DepartmentRepository;
import com.mediintel.repository.DoctorRepository;
import com.mediintel.repository.DoctorScheduleRepository;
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
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AppointmentManagementIntegrationTest {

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
    private DoctorScheduleRepository scheduleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long doctorId;
    private String doctorToken;
    private String pat1Token;
    private String pat2Token;

    @BeforeEach
    void setup() throws Exception {
        Department dept = departmentRepository.findAll().stream().findFirst().orElseGet(() -> {
            Department d = new Department();
            d.setName("Appt Dept");
            d.setCode("APTD");
            d.setIsActive(true);
            return departmentRepository.save(d);
        });

        User docUser = userRepository.findByEmailIgnoreCase("doc-apt@mediintel.local").orElseGet(() -> {
            User u = new User();
            u.setFullName("Dr. Appointment");
            u.setEmail("doc-apt@mediintel.local");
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
            doc.setDoctorCode("DOC-APT-001");
            doc.setLicenseNumber("LIC-APT-001");
            doc.setSpecialization("Cardiology");
            doc.setQualifications("MBBS, MD");
            doc.setConsultationFee(BigDecimal.valueOf(800));
            doc.setIsAvailable(true);
            doc.setMaxDailyAppointments(20);
            Doctor saved = doctorRepository.save(doc);

            DoctorSchedule tuesday = new DoctorSchedule();
            tuesday.setDoctor(saved);
            tuesday.setDayOfWeek(DayOfWeek.TUESDAY);
            tuesday.setStartTime(LocalTime.of(9, 0));
            tuesday.setEndTime(LocalTime.of(13, 0));
            tuesday.setSlotDurationMinutes(30);
            tuesday.setIsActive(true);
            scheduleRepository.save(tuesday);

            return saved;
        });
        doctorId = doctor.getId();
        doctorToken = login("doc-apt@mediintel.local", "Password@123");

        if (!userRepository.existsByEmailIgnoreCase("pat1-apt@mediintel.local")) {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\"Pat One Apt\",\"email\":\"pat1-apt@mediintel.local\",\"password\":\"Password@123\",\"gender\":\"MALE\"}"))
                    .andExpect(status().isCreated());
        }
        if (!userRepository.existsByEmailIgnoreCase("pat2-apt@mediintel.local")) {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\"Pat Two Apt\",\"email\":\"pat2-apt@mediintel.local\",\"password\":\"Password@123\",\"gender\":\"FEMALE\"}"))
                    .andExpect(status().isCreated());
        }
        pat1Token = login("pat1-apt@mediintel.local", "Password@123");
        pat2Token = login("pat2-apt@mediintel.local", "Password@123");
    }

    @Test
    void bookingConflictsMaxFourRuleCancellationAndWorkload() throws Exception {
        LocalDate tuesday1 = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.TUESDAY));
        LocalDate tuesday2 = tuesday1.plusWeeks(1);
        LocalDate tuesday3 = tuesday1.plusWeeks(2);
        LocalDate tuesday4 = tuesday1.plusWeeks(3);
        LocalDate tuesday5 = tuesday1.plusWeeks(4);

        // Book slot 09:00 on tuesday1 for Patient 1
        String book1 = """
                {
                  "doctorId": %d,
                  "appointmentDate": "%s",
                  "startTime": "09:00:00",
                  "reason": "Chest checkup"
                }
                """.formatted(doctorId, tuesday1);
        MvcResult r1 = mockMvc.perform(post("/api/appointments/book")
                        .header("Authorization", "Bearer " + pat1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(book1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"))
                .andReturn();
        long appt1Id = objectMapper.readTree(r1.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Doctor slot check shows 09:00 is no longer available
        mockMvc.perform(get("/api/doctor-schedules/doctor/" + doctorId + "/slots")
                        .header("Authorization", "Bearer " + pat2Token)
                        .param("date", tuesday1.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.slots[0].available").value(false))
                .andExpect(jsonPath("$.data.slots[1].available").value(true));

        // Patient 2 cannot book the same 09:00 slot -> 409 Conflict
        mockMvc.perform(post("/api/appointments/book")
                        .header("Authorization", "Bearer " + pat2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(book1))
                .andExpect(status().isConflict());

        // Patient 2 cannot view or cancel Patient 1's appointment -> 403 Forbidden
        mockMvc.perform(get("/api/appointments/" + appt1Id)
                        .header("Authorization", "Bearer " + pat2Token))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/appointments/" + appt1Id + "/cancel")
                        .header("Authorization", "Bearer " + pat2Token))
                .andExpect(status().isForbidden());

        // Book 3 more active appointments for Patient 1 (total = 4)
        for (LocalDate d : new LocalDate[]{tuesday2, tuesday3, tuesday4}) {
            String req = """
                    {
                      "doctorId": %d,
                      "appointmentDate": "%s",
                      "startTime": "09:30:00",
                      "reason": "Follow up"
                    }
                    """.formatted(doctorId, d);
            mockMvc.perform(post("/api/appointments/book")
                            .header("Authorization", "Bearer " + pat1Token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(req))
                    .andExpect(status().isCreated());
        }

        // 5th active appointment must fail with 400 Bad Request
        String fifthReq = """
                {
                  "doctorId": %d,
                  "appointmentDate": "%s",
                  "startTime": "10:00:00",
                  "reason": "Fifth booking"
                }
                """.formatted(doctorId, tuesday5);
        mockMvc.perform(post("/api/appointments/book")
                        .header("Authorization", "Bearer " + pat1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fifthReq))
                .andExpect(status().isBadRequest());

        // Cancel appt1 -> frees 09:00 slot AND drops active count to 3
        mockMvc.perform(patch("/api/appointments/" + appt1Id + "/cancel")
                        .header("Authorization", "Bearer " + pat1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cancellationReason\":\"Rescheduling\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        // Patient 2 can now book that freed 09:00 slot!
        mockMvc.perform(post("/api/appointments/book")
                        .header("Authorization", "Bearer " + pat2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(book1))
                .andExpect(status().isCreated());

        // Doctor workload shows live counts (4 upcoming, 1 cancelled)
        mockMvc.perform(get("/api/doctors/" + doctorId + "/workload")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.upcomingAppointments").value(4))
                .andExpect(jsonPath("$.data.cancelledAppointments").value(1));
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
