package com.mediintel.dto.resource;

import java.time.LocalDateTime;

public record SchedulerRunSummaryDto(
        int appointmentRemindersCreated,
        int bedShortageAlertsCreated,
        int lowStockAlertsCreated,
        int equipmentMaintenanceAlertsCreated,
        int doctorWorkloadAlertsCreated,
        int operationalSummariesCreated,
        LocalDateTime executedAt
) {
}
