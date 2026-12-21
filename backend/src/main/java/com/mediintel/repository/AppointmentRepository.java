package com.mediintel.repository;

import com.mediintel.entity.Appointment;
import com.mediintel.entity.AppointmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @EntityGraph(attributePaths = {"patient", "patient.user", "doctor", "doctor.user", "department"})
    List<Appointment> findByAppointmentDateBetweenAndStatusIn(
            LocalDate startDate,
            LocalDate endDate,
            Collection<AppointmentStatus> statuses
    );

    @EntityGraph(attributePaths = {"patient", "patient.user", "doctor", "doctor.user", "department"})
    Optional<Appointment> findWithDetailsById(Long id);

    boolean existsByAppointmentCode(String appointmentCode);

    long countByPatientIdAndStatusIn(Long patientId, Collection<AppointmentStatus> statuses);

    long countByDoctorIdAndAppointmentDateAndStatusIn(
            Long doctorId,
            LocalDate appointmentDate,
            Collection<AppointmentStatus> statuses
    );

    long countByDoctorIdAndStatusIn(Long doctorId, Collection<AppointmentStatus> statuses);

    List<Appointment> findByDoctorIdAndAppointmentDateAndStatusIn(
            Long doctorId,
            LocalDate appointmentDate,
            Collection<AppointmentStatus> statuses
    );

    @Query("""
            SELECT COUNT(a) > 0 FROM Appointment a
            WHERE a.patient.id = :patientId
              AND a.appointmentDate = :date
              AND a.status IN :activeStatuses
              AND a.startTime < :endTime
              AND a.endTime > :startTime
            """)
    boolean existsPatientTimeConflict(
            @Param("patientId") Long patientId,
            @Param("date") LocalDate date,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("activeStatuses") Collection<AppointmentStatus> activeStatuses
    );

    @Query("""
            SELECT COUNT(a) > 0 FROM Appointment a
            WHERE a.doctor.id = :doctorId
              AND a.appointmentDate = :date
              AND a.status IN :activeStatuses
              AND a.startTime < :endTime
              AND a.endTime > :startTime
            """)
    boolean existsDoctorTimeConflict(
            @Param("doctorId") Long doctorId,
            @Param("date") LocalDate date,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("activeStatuses") Collection<AppointmentStatus> activeStatuses
    );

    @EntityGraph(attributePaths = {"patient", "patient.user", "doctor", "doctor.user", "department"})
    @Query(
            value = """
                    SELECT a FROM Appointment a
                    WHERE (:patientId IS NULL OR a.patient.id = :patientId)
                      AND (:doctorId IS NULL OR a.doctor.id = :doctorId)
                      AND (:departmentId IS NULL OR a.department.id = :departmentId)
                      AND (:status IS NULL OR a.status = :status)
                      AND (:fromDate IS NULL OR a.appointmentDate >= :fromDate)
                      AND (:toDate IS NULL OR a.appointmentDate <= :toDate)
                    """,
            countQuery = """
                    SELECT COUNT(a) FROM Appointment a
                    WHERE (:patientId IS NULL OR a.patient.id = :patientId)
                      AND (:doctorId IS NULL OR a.doctor.id = :doctorId)
                      AND (:departmentId IS NULL OR a.department.id = :departmentId)
                      AND (:status IS NULL OR a.status = :status)
                      AND (:fromDate IS NULL OR a.appointmentDate >= :fromDate)
                      AND (:toDate IS NULL OR a.appointmentDate <= :toDate)
                    """
    )
    Page<Appointment> searchAppointments(
            @Param("patientId") Long patientId,
            @Param("doctorId") Long doctorId,
            @Param("departmentId") Long departmentId,
            @Param("status") AppointmentStatus status,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );
}
