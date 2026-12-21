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
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ResourceOptimizationAndSchedulerIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private DoctorRepository doctorRepository;
    @Autowired private DoctorScheduleRepository scheduleRepository;
    @Autowired private PatientRepository patientRepository;
    @Autowired private WardRepository wardRepository;
    @Autowired private BedRepository bedRepository;
    @Autowired private AdmissionRepository admissionRepository;
    @Autowired private InventoryItemRepository inventoryItemRepository;
    @Autowired private EquipmentRepository equipmentRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String adminToken;
    private String staffToken;
    private Long deptId;
    private Long icuWardId;
    private Long genWardId;
    private Long docBusyId;
    private Long docLightId;
    private Long pat1Id;
    private Long pat2Id;

    @BeforeEach
    void setup() throws Exception {
        ensureUser("admin-opt@mediintel.local", "Opt Admin", Role.ADMIN);
        ensureUser("staff-opt@mediintel.local", "Opt Staff", Role.STAFF);

        Department dept = departmentRepository.findAll().stream()
                .filter(d -> "OPT".equals(d.getCode()))
                .findFirst()
                .orElseGet(() -> {
                    Department d = new Department();
                    d.setName("Optimization Dept");
                    d.setCode("OPT");
                    d.setIsActive(true);
                    return departmentRepository.save(d);
                });
        deptId = dept.getId();

        Doctor docBusy = ensureDoctor("doc-busy-opt@mediintel.local", "Dr Busy Opt", "DOC-OPT-1", "LIC-OPT-1", dept);
        Doctor docLight = ensureDoctor("doc-light-opt@mediintel.local", "Dr Light Opt", "DOC-OPT-2", "LIC-OPT-2", dept);
        docBusyId = docBusy.getId();
        docLightId = docLight.getId();

        LocalDate tomorrow = LocalDate.now().plusDays(1);
        ensureSchedule(docBusy, tomorrow.getDayOfWeek());
        ensureSchedule(docLight, tomorrow.getDayOfWeek());

        pat1Id = ensurePatient("pat1-opt@mediintel.local", "Pat Opt 1", "PAT-OPT-001");
        pat2Id = ensurePatient("pat2-opt@mediintel.local", "Pat Opt 2", "PAT-OPT-002");

        Ward icu = ensureWard("ICU Opt Ward", WardType.ICU, "ICU-OPT-1");
        Ward gen = ensureWard("General Opt Ward", WardType.GENERAL, "GEN-OPT-1");
        icuWardId = icu.getId();
        genWardId = gen.getId();

        if (!inventoryItemRepository.existsBySkuIgnoreCase("SKU-OPT-LOW")) {
            InventoryItem low = new InventoryItem();
            low.setSku("SKU-OPT-LOW");
            low.setName("Opt Low Saline");
            low.setCategory(InventoryCategory.CONSUMABLE);
            low.setQuantityAvailable(3);
            low.setUnit("BOTTLES");
            low.setMinStockLevel(10);
            low.setUnitPrice(BigDecimal.valueOf(50));
            inventoryItemRepository.save(low);
        }

        if (!equipmentRepository.existsByAssetCodeIgnoreCase("EQP-OPT-MAINT")) {
            Equipment eq = new Equipment();
            eq.setAssetCode("EQP-OPT-MAINT");
            eq.setName("Opt Monitor");
            eq.setCategory("Monitoring");
            eq.setDepartment(dept);
            eq.setStatus(EquipmentStatus.AVAILABLE);
            eq.setNextMaintenanceDate(LocalDate.now().plusDays(2));
            equipmentRepository.save(eq);
        }

        adminToken = login("admin-opt@mediintel.local");
        staffToken = login("staff-opt@mediintel.local");
    }

    @Test
    void priorityBedRecommendationAndConcurrentResourceAllocationSafe() throws Exception {
        // CRITICAL severity routes to ICU; MEDIUM severity routes to GENERAL
        mockMvc.perform(get("/api/resources/recommend-bed?severity=CRITICAL")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wardType").value("ICU"));

        mockMvc.perform(get("/api/resources/recommend-bed?severity=MEDIUM")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wardType").value("GENERAL"));

        // Create a dedicated ward with strictly 1 bed for concurrency test
        Ward singleWard = new Ward();
        singleWard.setName("Race Test Ward " + System.nanoTime());
        singleWard.setWardType(WardType.EMERGENCY);
        singleWard.setFloorNumber(1);
        singleWard.setTotalCapacity(1);
        singleWard.setDailyRate(BigDecimal.valueOf(1500));
        singleWard = wardRepository.save(singleWard);

        Bed onlyBed = new Bed();
        onlyBed.setWard(singleWard);
        onlyBed.setBedNumber("RACE-" + System.nanoTime());
        onlyBed.setStatus(BedStatus.AVAILABLE);
        onlyBed = bedRepository.save(onlyBed);

        Patient p1 = patientRepository.findById(pat1Id).orElseThrow();
        Patient p2 = patientRepository.findById(pat2Id).orElseThrow();
        Doctor d1 = doctorRepository.findById(docBusyId).orElseThrow();

        Admission adm1 = createAdmission("ADM-RACE-1-" + System.nanoTime(), p1, d1, singleWard);
        Admission adm2 = createAdmission("ADM-RACE-2-" + System.nanoTime(), p2, d1, singleWard);

        long targetBedId = onlyBed.getId();
        long targetWardId = singleWard.getId();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<Integer>> futures = new ArrayList<>();
        for (Admission adm : List.of(adm1, adm2)) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                String body = """
                        {
                          "resourceType": "BED",
                          "admissionId": %d,
                          "preferredWardId": %d,
                          "bedId": %d,
                          "severity": "HIGH"
                        }
                        """.formatted(adm.getId(), targetWardId, targetBedId);
                return mockMvc.perform(post("/api/resources/allocate")
                                .header("Authorization", "Bearer " + staffToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                        .andReturn().getResponse().getStatus();
            }));
        }

        ready.await();
        start.countDown();

        int s1 = futures.get(0).get();
        int s2 = futures.get(1).get();
        pool.shutdown();

        long successCount = List.of(s1, s2).stream().filter(s -> s == 200).count();
        long failureCount = List.of(s1, s2).stream().filter(s -> s >= 400).count();
        assertEquals(1, successCount, "Strictly one concurrent allocation should win the single bed");
        assertEquals(1, failureCount, "Second concurrent allocation must be rejected cleanly");
    }

    @Test
    void workloadAwareDoctorRecommendationRanksLessLoadedDoctorFirst() throws Exception {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        // Book one appointment with docBusy so docLight has 0% utilization vs docBusy > 0%
        String bookBusy = """
                {
                  "patientId": %d,
                  "doctorId": %d,
                  "appointmentDate": "%s",
                  "startTime": "09:00:00",
                  "endTime": "09:30:00",
                  "reason": "Load test"
                }
                """.formatted(pat1Id, docBusyId, tomorrow);

        mockMvc.perform(post("/api/appointments/book")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookBusy))
                .andExpect(status().isCreated());

        MvcResult recRes = mockMvc.perform(get("/api/resources/recommend-doctor?departmentId=" + deptId + "&date=" + tomorrow)
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode data = objectMapper.readTree(recRes.getResponse().getContentAsString()).path("data");
        assertEquals(docLightId.longValue(), data.get(0).path("doctorId").asLong());
    }

    @Test
    void automatedSchedulerCreatesAlertsWithoutDuplicatesOnRepeatedRuns() throws Exception {
        mockMvc.perform(post("/api/resources/run-alerts")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());

        MvcResult first = mockMvc.perform(post("/api/resources/run-alerts")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode d1 = objectMapper.readTree(first.getResponse().getContentAsString()).path("data");
        int firstTotal = d1.path("lowStockAlertsCreated").asInt()
                + d1.path("equipmentMaintenanceAlertsCreated").asInt()
                + d1.path("operationalSummariesCreated").asInt();
        assertEquals(true, firstTotal > 0, "Initial sweep should create low stock, maintenance, and daily summary alerts");

        mockMvc.perform(post("/api/resources/run-alerts")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.appointmentRemindersCreated").value(0))
                .andExpect(jsonPath("$.data.bedShortageAlertsCreated").value(0))
                .andExpect(jsonPath("$.data.lowStockAlertsCreated").value(0))
                .andExpect(jsonPath("$.data.equipmentMaintenanceAlertsCreated").value(0))
                .andExpect(jsonPath("$.data.doctorWorkloadAlertsCreated").value(0))
                .andExpect(jsonPath("$.data.operationalSummariesCreated").value(0));
    }

    private Admission createAdmission(String code, Patient p, Doctor d, Ward w) {
        Admission adm = new Admission();
        adm.setAdmissionCode(code);
        adm.setPatient(p);
        adm.setAdmittingDoctor(d);
        adm.setWard(w);
        adm.setSeverity(SeverityLevel.HIGH);
        adm.setStatus(AdmissionStatus.ADMITTED);
        adm.setReason("Concurrent bed test");
        return admissionRepository.save(adm);
    }

    private Ward ensureWard(String name, WardType type, String bedCode) {
        Ward w = wardRepository.findAllByOrderByIdAsc().stream()
                .filter(existing -> existing.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElseGet(() -> {
                    Ward created = new Ward();
                    created.setName(name);
                    created.setWardType(type);
                    created.setFloorNumber(1);
                    created.setTotalCapacity(5);
                    created.setDailyRate(BigDecimal.valueOf(2000));
                    return wardRepository.save(created);
                });
        if (!bedRepository.existsByWardIdAndBedNumberIgnoreCase(w.getId(), bedCode)) {
            Bed b = new Bed();
            b.setWard(w);
            b.setBedNumber(bedCode);
            b.setStatus(BedStatus.AVAILABLE);
            bedRepository.save(b);
        }
        return w;
    }

    private void ensureSchedule(Doctor doc, DayOfWeek dow) {
        if (scheduleRepository.findByDoctorIdAndDayOfWeekAndIsActiveTrueOrderByStartTimeAsc(doc.getId(), dow).isEmpty()) {
            DoctorSchedule s = new DoctorSchedule();
            s.setDoctor(doc);
            s.setDayOfWeek(dow);
            s.setStartTime(LocalTime.of(9, 0));
            s.setEndTime(LocalTime.of(12, 0));
            s.setSlotDurationMinutes(30);
            s.setIsActive(true);
            scheduleRepository.save(s);
        }
    }

    private Doctor ensureDoctor(String email, String name, String code, String lic, Department dept) {
        User u = ensureUser(email, name, Role.DOCTOR);
        return doctorRepository.findByUserId(u.getId()).orElseGet(() -> {
            Doctor doc = new Doctor();
            doc.setUser(u);
            doc.setDepartment(dept);
            doc.setDoctorCode(code);
            doc.setLicenseNumber(lic);
            doc.setSpecialization("General");
            doc.setQualifications("MBBS, MD");
            doc.setConsultationFee(BigDecimal.valueOf(600));
            doc.setIsAvailable(true);
            doc.setMaxDailyAppointments(10);
            return doctorRepository.save(doc);
        });
    }

    private Long ensurePatient(String email, String name, String code) {
        User u = ensureUser(email, name, Role.PATIENT);
        return patientRepository.findByUserId(u.getId()).map(Patient::getId).orElseGet(() -> {
            Patient p = new Patient();
            p.setUser(u);
            p.setPatientCode(code);
            p.setGender(Gender.MALE);
            p.setAge(40);
            return patientRepository.save(p).getId();
        });
    }

    private User ensureUser(String email, String name, Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User u = new User();
            u.setFullName(name);
            u.setEmail(email);
            u.setPasswordHash(passwordEncoder.encode("Password@123"));
            u.setRole(role);
            u.setStatus(UserStatus.ACTIVE);
            return userRepository.save(u);
        });
    }

    private String login(String email) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password@123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("token").asText();
    }
}
