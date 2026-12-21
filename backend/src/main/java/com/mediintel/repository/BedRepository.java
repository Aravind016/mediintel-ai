package com.mediintel.repository;

import com.mediintel.entity.Bed;
import com.mediintel.entity.BedStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BedRepository extends JpaRepository<Bed, Long> {

    boolean existsByWardIdAndBedNumberIgnoreCase(Long wardId, String bedNumber);

    long countByWardId(Long wardId);

    long countByWardIdAndStatus(Long wardId, BedStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Bed b JOIN FETCH b.ward WHERE b.id = :id")
    Optional<Bed> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Bed b JOIN FETCH b.ward WHERE b.ward.id = :wardId AND b.status = :status ORDER BY b.id ASC")
    List<Bed> findByWardIdAndStatusForUpdate(@Param("wardId") Long wardId, @Param("status") BedStatus status);

    @EntityGraph(attributePaths = "ward")
    @Query(
            value = """
                    SELECT b FROM Bed b
                    WHERE (:wardId IS NULL OR b.ward.id = :wardId)
                      AND (:status IS NULL OR b.status = :status)
                    """,
            countQuery = """
                    SELECT COUNT(b) FROM Bed b
                    WHERE (:wardId IS NULL OR b.ward.id = :wardId)
                      AND (:status IS NULL OR b.status = :status)
                    """
    )
    Page<Bed> searchBeds(@Param("wardId") Long wardId, @Param("status") BedStatus status, Pageable pageable);
}
