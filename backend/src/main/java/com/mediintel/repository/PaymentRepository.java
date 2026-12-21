package com.mediintel.repository;

import com.mediintel.entity.Payment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    boolean existsByPaymentReference(String paymentReference);

    @EntityGraph(attributePaths = {"bill", "patient", "patient.user"})
    List<Payment> findByBillIdOrderByPaymentDateDesc(Long billId);

    @EntityGraph(attributePaths = {"bill", "patient", "patient.user"})
    List<Payment> findByPatientIdOrderByPaymentDateDesc(Long patientId);
}
