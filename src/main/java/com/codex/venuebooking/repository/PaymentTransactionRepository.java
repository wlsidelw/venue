package com.codex.venuebooking.repository;

import com.codex.venuebooking.domain.PaymentTransaction;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    Optional<PaymentTransaction> findByReservationId(Long reservationId);

    List<PaymentTransaction> findByReservationIdIn(Collection<Long> reservationIds);
}
