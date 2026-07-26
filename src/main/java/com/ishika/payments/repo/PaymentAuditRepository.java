package com.ishika.payments.repo;

import com.ishika.payments.entity.PaymentAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PaymentAuditRepository extends JpaRepository<PaymentAudit, Long> {

    List<PaymentAudit> findByPaymentId(Long paymentId);

    List<PaymentAudit> findByAction(String action);

    List<PaymentAudit> findByStatus(String status);

    List<PaymentAudit> findByPaymentIdAndCreatedAtBetween(Long paymentId, LocalDateTime startDate, LocalDateTime endDate);
}
