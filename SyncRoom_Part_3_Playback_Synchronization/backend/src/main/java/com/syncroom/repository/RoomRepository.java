package com.syncroom.repository;

import com.syncroom.domain.entity.Room;
import com.syncroom.domain.enums.RoomStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room, Long> {
    Optional<Room> findByRoomCodeIgnoreCase(String roomCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Room r WHERE r.id = :id")
    Optional<Room> findByIdForUpdate(@Param("id") Long id);

    List<Room> findByStatusOrderByCreatedAtDesc(RoomStatus status);
    List<Room> findByStatusAndIsPrivateFalseOrderByCreatedAtDesc(RoomStatus status);
    long countByStatus(RoomStatus status);
}
