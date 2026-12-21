package com.mediintel.repository;

import com.mediintel.entity.Gender;
import com.mediintel.entity.Patient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PatientRepository extends JpaRepository<Patient, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<Patient> findByUserId(Long userId);

    @EntityGraph(attributePaths = "user")
    Optional<Patient> findWithUserById(Long id);

    Optional<Patient> findByPatientCode(String patientCode);

    boolean existsByPatientCode(String patientCode);

    @EntityGraph(attributePaths = "user")
    @Query(
            value = """
                    SELECT p FROM Patient p
                    JOIN p.user u
                    WHERE (:gender IS NULL OR p.gender = :gender)
                      AND (:bloodGroup IS NULL OR p.bloodGroup = :bloodGroup)
                      AND (:search IS NULL OR LOWER(p.patientCode) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(COALESCE(u.phone, '')) LIKE LOWER(CONCAT('%', :search, '%')))
                    """,
            countQuery = """
                    SELECT COUNT(p) FROM Patient p
                    JOIN p.user u
                    WHERE (:gender IS NULL OR p.gender = :gender)
                      AND (:bloodGroup IS NULL OR p.bloodGroup = :bloodGroup)
                      AND (:search IS NULL OR LOWER(p.patientCode) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(COALESCE(u.phone, '')) LIKE LOWER(CONCAT('%', :search, '%')))
                    """
    )
    Page<Patient> searchPatients(
            @Param("gender") Gender gender,
            @Param("bloodGroup") String bloodGroup,
            @Param("search") String search,
            Pageable pageable
    );

    @EntityGraph(attributePaths = "user")
    @Query(
            value = """
                    SELECT DISTINCT p FROM Patient p
                    JOIN p.user u
                    WHERE (:gender IS NULL OR p.gender = :gender)
                      AND (:bloodGroup IS NULL OR p.bloodGroup = :bloodGroup)
                      AND (:search IS NULL OR LOWER(p.patientCode) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(COALESCE(u.phone, '')) LIKE LOWER(CONCAT('%', :search, '%')))
                      AND (
                           EXISTS (SELECT 1 FROM Appointment a WHERE a.patient.id = p.id AND a.doctor.id = :doctorId)
                        OR EXISTS (SELECT 1 FROM Admission adm WHERE adm.patient.id = p.id AND adm.admittingDoctor.id = :doctorId)
                        OR EXISTS (SELECT 1 FROM MedicalRecord mr WHERE mr.patient.id = p.id AND mr.doctor.id = :doctorId)
                      )
                    """,
            countQuery = """
                    SELECT COUNT(DISTINCT p) FROM Patient p
                    JOIN p.user u
                    WHERE (:gender IS NULL OR p.gender = :gender)
                      AND (:bloodGroup IS NULL OR p.bloodGroup = :bloodGroup)
                      AND (:search IS NULL OR LOWER(p.patientCode) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(COALESCE(u.phone, '')) LIKE LOWER(CONCAT('%', :search, '%')))
                      AND (
                           EXISTS (SELECT 1 FROM Appointment a WHERE a.patient.id = p.id AND a.doctor.id = :doctorId)
                        OR EXISTS (SELECT 1 FROM Admission adm WHERE adm.patient.id = p.id AND adm.admittingDoctor.id = :doctorId)
                        OR EXISTS (SELECT 1 FROM MedicalRecord mr WHERE mr.patient.id = p.id AND mr.doctor.id = :doctorId)
                      )
                    """
    )
    Page<Patient> searchAssignedPatientsForDoctor(
            @Param("doctorId") Long doctorId,
            @Param("gender") Gender gender,
            @Param("bloodGroup") String bloodGroup,
            @Param("search") String search,
            Pageable pageable
    );
}
