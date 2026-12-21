package com.mediintel.dto.billing;

import com.mediintel.entity.PaymentMethod;
import com.mediintel.entity.PaymentStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record RecordPaymentRequest(
        @NotNull(message = "Bill ID is required")
        Long billId,

        @NotNull(message = "Payment amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
        BigDecimal amount,

        @NotNull(message = "Payment method is required")
        PaymentMethod paymentMethod,

        PaymentStatus status,

        @Size(max = 300)
        String transactionNotes
) {
}
