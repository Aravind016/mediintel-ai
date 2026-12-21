package com.mediintel.dto.billing;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CreateBillRequest(
        @NotNull(message = "Patient ID is required")
        Long patientId,

        Long admissionId,
        Long appointmentId,
        LocalDate dueDate,

        @DecimalMin("0.0")
        BigDecimal taxAmount,

        @DecimalMin("0.0")
        BigDecimal discountAmount,

        @Size(max = 500)
        String notes,

        @NotEmpty(message = "At least one bill item is required")
        @Valid
        List<CreateBillItemRequest> items
) {
}
