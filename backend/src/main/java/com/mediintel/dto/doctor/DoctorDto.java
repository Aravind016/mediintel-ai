package com.mediintel.dto.doctor;

import com.mediintel.entity.Department;
import com.mediintel.entity.Doctor;
import com.mediintel.entity.User;
import com.mediintel.entity.UserStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record DoctorDto(
        Long id,
        Long userId,
        String doctorCode,
        String fullName,
        String email,
        String phone,
        UserStatus accountStatus,
        Long departmentId,
        String departmentName,
        String departmentCode,
        String licenseNumber,
        String specialization,
        String qualifications,
        Integer experienceYears,
        BigDecimal consultationFee,
        Boolean isAvailable,
        Integer maxDailyAppointments,
        Instant createdAt,
        Instant updatedAt
) {
    public static DoctorDto from(Doctor doc) {
        User u = doc.getUser();
        Department d = doc.getDepartment();
        return new DoctorDto(
                doc.getId(),
                u.getId(),
                doc.getDoctorCode(),
                u.getFullName(),
                u.getEmail(),
                u.getPhone(),
                u.getStatus(),
                d.getId(),
                d.getName(),
                d.getCode(),
                doc.getLicenseNumber(),
                doc.getSpecialization(),
                doc.getQualifications(),
                doc.getExperienceYears(),
                doc.getConsultationFee(),
                doc.getIsAvailable(),
                doc.getMaxDailyAppointments(),
                doc.getCreatedAt(),
                doc.getUpdatedAt()
        );
    }
}
