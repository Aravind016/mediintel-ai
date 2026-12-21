package com.mediintel.dto.billing;

import com.mediintel.entity.Payment;
import com.mediintel.entity.PaymentMethod;
import com.mediintel.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentDto(
        Long id,
        String paymentReference,
        Long billId,
        String billNumber,
        Long patientId,
        String patientName,
        BigDecimal amount,
        PaymentMethod paymentMethod,
        PaymentStatus status,
        LocalDateTime paymentDate,
        String transactionNotes
) {
    public static PaymentDto from(Payment p) {
        return new PaymentDto(
                p.getId(),
                p.getPaymentReference(),
                p.getBill().getId(),
                p.getBill().getBillNumber(),
                p.getPatient().getId(),
                p.getPatient().getUser().getFullName(),
                p.getAmount(),
                p.getPaymentMethod(),
                p.getStatus(),
                p.getPaymentDate(),
                p.getTransactionNotes()
        );
    }
}
