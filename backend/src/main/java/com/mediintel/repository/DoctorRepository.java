package com.mediintel.repository;

import com.mediintel.entity.Doctor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    @EntityGraph(attributePaths = {"user", "department"})
    Optional<Doctor> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"user", "department"})
    Optional<Doctor> findByUserId(Long userId);

    boolean existsByDoctorCode(String doctorCode);

    boolean existsByLicenseNumberIgnoreCase(String licenseNumber);

    @EntityGraph(attributePaths = {"user", "department"})
    @Query(
            value = """
                    SELECT doc FROM Doctor doc
                    JOIN doc.user u
                    JOIN doc.department dep
                    WHERE (:departmentId IS NULL OR dep.id = :departmentId)
                      AND (:available IS NULL OR doc.isAvailable = :available)
                      AND (:specialization IS NULL OR LOWER(doc.specialization) LIKE LOWER(CONCAT('%', :specialization, '%')))
                      AND (:search IS NULL OR LOWER(doc.doctorCode) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(doc.specialization) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(dep.name) LIKE LOWER(CONCAT('%', :search, '%')))
                    """,
            countQuery = """
                    SELECT COUNT(doc) FROM Doctor doc
                    JOIN doc.user u
                    JOIN doc.department dep
                    WHERE (:departmentId IS NULL OR dep.id = :departmentId)
                      AND (:available IS NULL OR doc.isAvailable = :available)
                      AND (:specialization IS NULL OR LOWER(doc.specialization) LIKE LOWER(CONCAT('%', :specialization, '%')))
                      AND (:search IS NULL OR LOWER(doc.doctorCode) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(doc.specialization) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(dep.name) LIKE LOWER(CONCAT('%', :search, '%')))
                    """
    )
    Page<Doctor> searchDoctors(
            @Param("departmentId") Long departmentId,
            @Param("available") Boolean available,
            @Param("specialization") String specialization,
            @Param("search") String search,
            Pageable pageable
    );
}
