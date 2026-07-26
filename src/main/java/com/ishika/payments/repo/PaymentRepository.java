package com.ishika.payments.repo;

import com.ishika.payments.entity.Payment;
import com.ishika.payments.entity.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByTransactionId(String transactionId);

    Optional<Payment> findByReferenceNumber(String referenceNumber);

    List<Payment> findBySender(String sender);

    List<Payment> findByReceiver(String receiver);

    List<Payment> findByStatus(PaymentStatus status);

    @Query("SELECT p FROM Payment p WHERE p.status = :status AND p.createdAt BETWEEN :startDate AND :endDate")
    List<Payment> findByStatusAndDateRange(@Param("status") PaymentStatus status,
                                          @Param("startDate") LocalDateTime startDate,
                                          @Param("endDate") LocalDateTime endDate);

    @Query("SELECT p FROM Payment p WHERE p.sender = :sender AND p.status = :status")
    List<Payment> findBySenderAndStatus(@Param("sender") String sender, @Param("status") PaymentStatus status);

    @Query("SELECT p FROM Payment p WHERE p.receiver = :receiver AND p.status = :status")
    List<Payment> findByReceiverAndStatus(@Param("receiver") String receiver, @Param("status") PaymentStatus status);

    List<Payment> findByGatewayType(String gatewayType);
}
