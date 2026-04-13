package com.codex.venuebooking.repository;

import com.codex.venuebooking.domain.Room;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomRepository extends JpaRepository<Room, Long> {

    List<Room> findAllByOrderByNameAsc();

    List<Room> findByBranchIdOrderByNameAsc(Long branchId);
}

