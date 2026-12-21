package com.mediintel.scheduler;

import com.mediintel.dto.bed.WardAvailabilityDto;
import com.mediintel.dto.resource.SchedulerRunSummaryDto;
import com.mediintel.entity.*;
import com.mediintel.repository.*;
import com.mediintel.service.AppointmentService;
import com.mediintel.service.BedService;
import com.mediintel.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Component
public class HospitalOperationalScheduler {

    private static final Logger log = LoggerFactory.getLogger(HospitalOperationalScheduler.class);
    private static final double WORKLOAD_ALERT_RATIO = 0.85;

    private final AppointmentRepository appointmentRepository;
    private final BedService bedService;
    private final InventoryItemRepository inventoryItemRepository;
    private final EquipmentRepository equipmentRepository;
    private final DoctorRepository doctorRepository;
    private final AdmissionRepository admissionRepository;
    private final NotificationService notificationService;

    public HospitalOperationalScheduler(
            AppointmentRepository appointmentRepository,
            BedService bedService,
            InventoryItemRepository inventoryItemRepository,
            EquipmentRepository equipmentRepository,
            DoctorRepository doctorRepository,
            AdmissionRepository admissionRepository,
            NotificationService notificationService
    ) {
        this.appointmentRepository = appointmentRepository;
        this.bedService = bedService;
        this.inventoryItemRepository = inventoryItemRepository;
        this.equipmentRepository = equipmentRepository;
        this.doctorRepository = doctorRepository;
        this.admissionRepository = admissionRepository;
        this.notificationService = notificationService;
    }

    @Scheduled(cron = "0 */15 * * * *")
    @Transactional
    public int sendAppointmentReminders() {
        LocalDate today = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);
        List<Appointment> upcoming = appointmentRepository.findByAppointmentDateBetweenAndStatusIn(
                today,
                tomorrow,
                List.of(AppointmentStatus.SCHEDULED, AppointmentStatus.CONFIRMED)
        );
        int created = 0;
        for (Appointment appt : upcoming) {
            User patientUser = appt.getPatient().getUser();
            if (patientUser == null) continue;
            String dedupKey = "APPT_REMINDER:" + appt.getId() + ":" + appt.getAppointmentDate();
            String title = "Upcoming Appointment Reminder (" + appt.getAppointmentCode() + ")";
            String msg = "Reminder: you have an appointment with " + appt.getDoctor().getUser().getFullName()
                    + " (" + appt.getDepartment().getName() + ") on "
                    + appt.getAppointmentDate() + " at " + appt.getStartTime() + ".";
            if (notificationService.createAlertIfNotDuplicate(patientUser, null, title, msg, "APPOINTMENT_REMINDER", dedupKey)) {
                created++;
            }
        }
        return created;
    }

    @Scheduled(cron = "0 */10 * * * *")
    @Transactional
    public int checkBedShortages() {
        LocalDate today = LocalDate.now();
        int created = 0;
        for (WardAvailabilityDto ward : bedService.getWardAvailability()) {
            if (!ward.shortageAlert()) continue;
            String title = "Bed Shortage Alert: " + ward.wardName();
            String msg = ward.wardName() + " has only " + ward.availableBeds() + " of " + ward.totalBeds()
                    + " beds free (" + ward.occupancyPercent() + "% occupancy).";
            if (notificationService.createAlertIfNotDuplicate(null, "STAFF", title, msg, "BED_SHORTAGE", "BED_SHORTAGE_STAFF:" + ward.wardId() + ":" + today)) {
                created++;
            }
            if (notificationService.createAlertIfNotDuplicate(null, "ADMIN", title, msg, "BED_SHORTAGE", "BED_SHORTAGE_ADMIN:" + ward.wardId() + ":" + today)) {
                created++;
            }
        }
        return created;
    }

    @Scheduled(cron = "0 */15 * * * *")
    @Transactional
    public int checkLowInventory() {
        LocalDate today = LocalDate.now();
        int created = 0;
        for (InventoryItem item : inventoryItemRepository.findLowStockItems()) {
            String title = "Low Inventory Alert: " + item.getName();
            String msg = item.getName() + " (" + item.getSku() + ") has " + item.getQuantityAvailable()
                    + " " + item.getUnit() + " remaining (minimum threshold: " + item.getMinStockLevel() + ").";
            if (notificationService.createAlertIfNotDuplicate(null, "STAFF", title, msg, "LOW_INVENTORY", "LOW_STOCK_STAFF:" + item.getId() + ":" + today)) {
                created++;
            }
            if (notificationService.createAlertIfNotDuplicate(null, "ADMIN", title, msg, "LOW_INVENTORY", "LOW_STOCK_ADMIN:" + item.getId() + ":" + today)) {
                created++;
            }
        }
        return created;
    }

    @Scheduled(cron = "0 0 8 * * *")
    @Transactional
    public int checkEquipmentMaintenance() {
        LocalDate today = LocalDate.now();
        LocalDate horizon = today.plusDays(7);
        int created = 0;
        List<Equipment> due = equipmentRepository.findByNextMaintenanceDateLessThanEqualAndStatusNot(horizon, EquipmentStatus.RETIRED);
        for (Equipment eq : due) {
            String title = "Equipment Maintenance Due: " + eq.getAssetCode();
            String msg = eq.getName() + " (" + eq.getAssetCode() + ") is scheduled for maintenance on "
                    + eq.getNextMaintenanceDate() + " (current status: " + eq.getStatus() + ").";
            if (notificationService.createAlertIfNotDuplicate(null, "STAFF", title, msg, "EQUIPMENT_MAINTENANCE", "EQUIP_MAINT_STAFF:" + eq.getId() + ":" + today)) {
                created++;
            }
            if (notificationService.createAlertIfNotDuplicate(null, "ADMIN", title, msg, "EQUIPMENT_MAINTENANCE", "EQUIP_MAINT_ADMIN:" + eq.getId() + ":" + today)) {
                created++;
            }
        }
        return created;
    }

    @Scheduled(cron = "0 0 */2 * * *")
    @Transactional
    public int checkDoctorWorkload() {
        LocalDate today = LocalDate.now();
        int created = 0;
        List<Doctor> doctors = doctorRepository.searchDoctors(null, true, null, null, PageRequest.of(0, 100)).getContent();
        for (Doctor doc : doctors) {
            int maxDaily = doc.getMaxDailyAppointments() != null && doc.getMaxDailyAppointments() > 0
                    ? doc.getMaxDailyAppointments()
                    : 20;
            long bookedToday = appointmentRepository.countByDoctorIdAndAppointmentDateAndStatusIn(
                    doc.getId(), today, AppointmentService.SLOT_BLOCKING_STATUSES
            );
            long threshold = Math.max(1L, (long) Math.ceil(maxDaily * WORKLOAD_ALERT_RATIO));
            if (bookedToday >= threshold) {
                String docName = doc.getUser().getFullName();
                String title = "High Daily Schedule Load: " + docName;
                String msg = docName + " has " + bookedToday + " of " + maxDaily
                        + " appointments scheduled for " + today + " (operational load warning).";
                if (notificationService.createAlertIfNotDuplicate(doc.getUser(), null, title, msg, "DOCTOR_WORKLOAD", "DOCTOR_WORKLOAD_DOC:" + doc.getId() + ":" + today)) {
                    created++;
                }
                if (notificationService.createAlertIfNotDuplicate(null, "ADMIN", title, msg, "DOCTOR_WORKLOAD", "DOCTOR_WORKLOAD_ADMIN:" + doc.getId() + ":" + today)) {
                    created++;
                }
            }
        }
        return created;
    }

    @Scheduled(cron = "0 0 7 * * *")
    @Transactional
    public int sendDailyOperationalSummary() {
        LocalDate today = LocalDate.now();
        List<WardAvailabilityDto> wards = bedService.getWardAvailability();
        long availBeds = wards.stream().mapToLong(WardAvailabilityDto::availableBeds).sum();
        long totalBeds = wards.stream().mapToLong(WardAvailabilityDto::totalBeds).sum();
        long activeAdmissions = admissionRepository.countByStatus(AdmissionStatus.ADMITTED);
        long lowStock = inventoryItemRepository.findLowStockItems().size();
        long todayAppts = appointmentRepository.findByAppointmentDateBetweenAndStatusIn(
                today, today, List.of(AppointmentStatus.SCHEDULED, AppointmentStatus.CONFIRMED)
        ).size();

        String title = "Daily Hospital Operational Summary (" + today + ")";
        String msg = String.format(
                "Beds: %d/%d available | Active Inpatients: %d | Today's Appointments: %d | Low-Stock SKUs: %d.",
                availBeds, totalBeds, activeAdmissions, todayAppts, lowStock
        );
        boolean created = notificationService.createAlertIfNotDuplicate(
                null, "ADMIN", title, msg, "OPERATIONAL_SUMMARY", "DAILY_SUMMARY:" + today
        );
        return created ? 1 : 0;
    }

    @Transactional
    public SchedulerRunSummaryDto runAllOperationalChecks() {
        int reminders = sendAppointmentReminders();
        int beds = checkBedShortages();
        int stock = checkLowInventory();
        int maint = checkEquipmentMaintenance();
        int workload = checkDoctorWorkload();
        int summary = sendDailyOperationalSummary();
        log.info("Operational alert sweep completed: reminders={}, beds={}, stock={}, maint={}, workload={}, summary={}",
                reminders, beds, stock, maint, workload, summary);
        return new SchedulerRunSummaryDto(
                reminders, beds, stock, maint, workload, summary, LocalDateTime.now()
        );
    }
}
