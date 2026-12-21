package com.mediintel;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediintel.entity.*;
import com.mediintel.repository.PatientRepository;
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

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BillingNotifsAdminIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken;
    private String billingToken;
    private String pat1Token;
    private String pat2Token;
    private Long pat1Id;
    private Long pat1UserId;

    @BeforeEach
    void setup() throws Exception {
        ensureUser("admin-bna@mediintel.local", "Admin BNA", Role.ADMIN);
        ensureUser("billing-bna@mediintel.local", "Billing BNA", Role.BILLING);

        User p1User = ensureUser("pat1-bna@mediintel.local", "Pat One BNA", Role.PATIENT);
        pat1UserId = p1User.getId();
        pat1Id = patientRepository.findByUserId(p1User.getId()).orElseGet(() -> {
            Patient p = new Patient();
            p.setUser(p1User);
            p.setPatientCode("PAT-BNA-001");
            p.setGender(Gender.FEMALE);
            p.setAge(27);
            return patientRepository.save(p);
        }).getId();

        User p2User = ensureUser("pat2-bna@mediintel.local", "Pat Two BNA", Role.PATIENT);
        if (patientRepository.findByUserId(p2User.getId()).isEmpty()) {
            Patient p = new Patient();
            p.setUser(p2User);
            p.setPatientCode("PAT-BNA-002");
            p.setGender(Gender.MALE);
            p.setAge(34);
            patientRepository.save(p);
        }

        adminToken = login("admin-bna@mediintel.local", "Password@123");
        billingToken = login("billing-bna@mediintel.local", "Password@123");
        pat1Token = login("pat1-bna@mediintel.local", "Password@123");
        pat2Token = login("pat2-bna@mediintel.local", "Password@123");
    }

    @Test
    void billingPaymentsInvoicePdfAndIsolation() throws Exception {
        String createBillJson = """
                {
                  "patientId": %d,
                  "taxAmount": 100.00,
                  "discountAmount": 50.00,
                  "notes": "OPD Visit & Lab",
                  "items": [
                    {"itemType": "CONSULTATION", "description": "Cardiology Consultation", "quantity": 1, "unitPrice": 1000.00},
                    {"itemType": "DIAGNOSTIC", "description": "ECG", "quantity": 1, "unitPrice": 500.00}
                  ]
                }
                """.formatted(pat1Id);

        // Patient cannot generate bills -> 403
        mockMvc.perform(post("/api/billing")
                        .header("Authorization", "Bearer " + pat1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBillJson))
                .andExpect(status().isForbidden());

        // Billing creates bill -> subtotal=1500, total=1550
        MvcResult billRes = mockMvc.perform(post("/api/billing")
                        .header("Authorization", "Bearer " + billingToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBillJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.subtotal").value(1500.00))
                .andExpect(jsonPath("$.data.totalAmount").value(1550.00))
                .andExpect(jsonPath("$.data.paymentStatus").value("PENDING"))
                .andReturn();
        long billId = objectMapper.readTree(billRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Record partial payment 550 -> PARTIAL
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + billingToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"billId\":" + billId + ",\"amount\":550.00,\"paymentMethod\":\"UPI\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PAID"));

        mockMvc.perform(get("/api/billing/" + billId)
                        .header("Authorization", "Bearer " + pat1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("PARTIAL"))
                .andExpect(jsonPath("$.data.balanceDue").value(1000.00));

        // Overpayment (1200 > 1000) rejected -> 400
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + billingToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"billId\":" + billId + ",\"amount\":1200.00,\"paymentMethod\":\"CARD\"}"))
                .andExpect(status().isBadRequest());

        // Pay remaining 1000 -> PAID
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + billingToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"billId\":" + billId + ",\"amount\":1000.00,\"paymentMethod\":\"CARD\"}"))
                .andExpect(status().isCreated());

        // Download PDF invoice as owning Patient 1
        MvcResult pdfRes = mockMvc.perform(get("/api/billing/" + billId + "/invoice")
                        .header("Authorization", "Bearer " + pat1Token))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        byte[] pdfBytes = pdfRes.getResponse().getContentAsByteArray();
        assertThat(new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        // Patient 2 cannot view or download Patient 1's bill/invoice -> 403
        mockMvc.perform(get("/api/billing/" + billId)
                        .header("Authorization", "Bearer " + pat2Token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/billing/" + billId + "/invoice")
                        .header("Authorization", "Bearer " + pat2Token))
                .andExpect(status().isForbidden());
    }

    @Test
    void notificationsDeduplicationAuditLogsAndSettings() throws Exception {
        String notifJson = """
                {
                  "recipientUserId": %d,
                  "title": "Bill Paid",
                  "message": "Your payment has been received.",
                  "alertType": "PAYMENT",
                  "channel": "IN_APP",
                  "dedupKey": "TEST_NOTIF_DUP_1"
                }
                """.formatted(pat1UserId);

        MvcResult nRes = mockMvc.perform(post("/api/notifications")
                        .header("Authorization", "Bearer " + billingToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(notifJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.deliveryStatus").value("SENT"))
                .andReturn();
        long notifId = objectMapper.readTree(nRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Duplicate dedupKey rejected
        mockMvc.perform(post("/api/notifications")
                        .header("Authorization", "Bearer " + billingToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(notifJson))
                .andExpect(status().isBadRequest());

        // Patient reads & marks notification read
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + pat1Token)
                        .param("unreadOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));

        mockMvc.perform(patch("/api/notifications/" + notifId + "/read")
                        .header("Authorization", "Bearer " + pat1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isRead").value(true));

        // Admin upserts setting & reads audit logs; Billing blocked with 403
        mockMvc.perform(put("/api/settings")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"settingKey\":\"MAX_ACTIVE_APPOINTMENTS_PER_PATIENT\",\"settingValue\":\"4\",\"description\":\"Max active appts\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.settingValue").value("4"));

        mockMvc.perform(get("/api/audit-logs")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").isNumber());

        mockMvc.perform(get("/api/audit-logs")
                        .header("Authorization", "Bearer " + billingToken))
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
