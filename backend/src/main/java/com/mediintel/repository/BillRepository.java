package com.mediintel.repository;

import com.mediintel.entity.Bill;
import com.mediintel.entity.BillPaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BillRepository extends JpaRepository<Bill, Long> {

    @EntityGraph(attributePaths = {"patient", "patient.user"})
    Optional<Bill> findWithDetailsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Bill b JOIN FETCH b.patient p JOIN FETCH p.user WHERE b.id = :id")
    Optional<Bill> findByIdForUpdate(@Param("id") Long id);

    boolean existsByBillNumber(String billNumber);

    @EntityGraph(attributePaths = {"patient", "patient.user"})
    @Query(
            value = """
                    SELECT b FROM Bill b
                    WHERE (:patientId IS NULL OR b.patient.id = :patientId)
                      AND (:status IS NULL OR b.paymentStatus = :status)
                    """,
            countQuery = """
                    SELECT COUNT(b) FROM Bill b
                    WHERE (:patientId IS NULL OR b.patient.id = :patientId)
                      AND (:status IS NULL OR b.paymentStatus = :status)
                    """
    )
    Page<Bill> searchBills(
            @Param("patientId") Long patientId,
            @Param("status") BillPaymentStatus status,
            Pageable pageable
    );
}
