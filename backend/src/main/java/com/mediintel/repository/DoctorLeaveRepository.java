package com.mediintel.repository;

import com.mediintel.entity.DoctorLeave;
import com.mediintel.entity.LeaveStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DoctorLeaveRepository extends JpaRepository<DoctorLeave, Long> {
    List<DoctorLeave> findByDoctorIdOrderByLeaveDateDesc(Long doctorId);
    Optional<DoctorLeave> findByDoctorIdAndLeaveDate(Long doctorId, LocalDate leaveDate);
    boolean existsByDoctorIdAndLeaveDateAndStatus(Long doctorId, LocalDate leaveDate, LeaveStatus status);
}
