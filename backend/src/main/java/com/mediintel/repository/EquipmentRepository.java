package com.mediintel.repository;

import com.mediintel.entity.Equipment;
import com.mediintel.entity.EquipmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface EquipmentRepository extends JpaRepository<Equipment, Long> {

    boolean existsByAssetCodeIgnoreCase(String assetCode);

    @EntityGraph(attributePaths = "department")
    Optional<Equipment> findWithDepartmentById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Equipment e LEFT JOIN FETCH e.department WHERE e.id = :id")
    Optional<Equipment> findByIdForUpdate(@Param("id") Long id);

    List<Equipment> findByNextMaintenanceDateLessThanEqualAndStatusNot(LocalDate date, EquipmentStatus excludedStatus);

    @EntityGraph(attributePaths = "department")
    @Query(
            value = """
                    SELECT e FROM Equipment e
                    WHERE (:departmentId IS NULL OR e.department.id = :departmentId)
                      AND (:status IS NULL OR e.status = :status)
                      AND (:search IS NULL OR LOWER(e.name) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(e.assetCode) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(e.category) LIKE LOWER(CONCAT('%', :search, '%')))
                    """,
            countQuery = """
                    SELECT COUNT(e) FROM Equipment e
                    WHERE (:departmentId IS NULL OR e.department.id = :departmentId)
                      AND (:status IS NULL OR e.status = :status)
                      AND (:search IS NULL OR LOWER(e.name) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(e.assetCode) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(e.category) LIKE LOWER(CONCAT('%', :search, '%')))
                    """
    )
    Page<Equipment> searchEquipment(
            @Param("departmentId") Long departmentId,
            @Param("status") EquipmentStatus status,
            @Param("search") String search,
            Pageable pageable
    );
}
