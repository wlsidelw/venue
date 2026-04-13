package com.codex.venuebooking.repository;

import com.codex.venuebooking.domain.Reservation;
import com.codex.venuebooking.domain.ReservationStatus;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByCustomerEmailOrderByStartAtDesc(String email);

    List<Reservation> findByRoomIdAndStatusInOrderByStartAtAsc(Long roomId, Collection<ReservationStatus> statuses);

    List<Reservation> findByRoomBranchIdOrderByStartAtDesc(Long branchId);
}

