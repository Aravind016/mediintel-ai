package com.mediintel.dto.billing;

import com.mediintel.entity.Bill;
import com.mediintel.entity.BillPaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record BillDto(
        Long id,
        String billNumber,
        Long patientId,
        String patientCode,
        String patientName,
        Long admissionId,
        Long appointmentId,
        LocalDate billDate,
        LocalDate dueDate,
        BigDecimal subtotal,
        BigDecimal taxAmount,
        BigDecimal discountAmount,
        BigDecimal totalAmount,
        BigDecimal paidAmount,
        BigDecimal balanceDue,
        BillPaymentStatus paymentStatus,
        String notes,
        List<BillItemDto> items
) {
    public static BillDto from(Bill b, List<BillItemDto> items) {
        BigDecimal balance = b.getTotalAmount().subtract(b.getPaidAmount()).max(BigDecimal.ZERO);
        return new BillDto(
                b.getId(),
                b.getBillNumber(),
                b.getPatient().getId(),
                b.getPatient().getPatientCode(),
                b.getPatient().getUser().getFullName(),
                b.getAdmission() != null ? b.getAdmission().getId() : null,
                b.getAppointment() != null ? b.getAppointment().getId() : null,
                b.getBillDate(),
                b.getDueDate(),
                b.getSubtotal(),
                b.getTaxAmount(),
                b.getDiscountAmount(),
                b.getTotalAmount(),
                b.getPaidAmount(),
                balance,
                b.getPaymentStatus(),
                b.getNotes(),
                items
        );
    }
}
