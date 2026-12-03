package com.syncroom.repository;

import com.syncroom.domain.entity.Member;
import com.syncroom.domain.enums.ConnectionStatus;
import com.syncroom.domain.enums.RoomStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByRoomIdAndUserId(Long roomId, Long userId);

    Optional<Member> findByRoomIdAndUserIdAndActiveTrue(Long roomId, Long userId);

    @Query("SELECT m FROM Member m JOIN FETCH m.user WHERE m.room.id = :roomId AND m.active = true ORDER BY m.joinedAt ASC")
    List<Member> findActiveByRoomIdWithUser(@Param("roomId") Long roomId);

    long countByRoomIdAndActiveTrue(Long roomId);

    long countByRoomIdAndActiveTrueAndConnectionStatus(Long roomId, ConnectionStatus connectionStatus);

    long countByActiveTrueAndConnectionStatus(ConnectionStatus connectionStatus);

    @Query("SELECT m FROM Member m JOIN FETCH m.room r JOIN FETCH r.host WHERE m.user.id = :userId AND m.active = true AND r.status = :status ORDER BY m.lastActiveAt DESC")
    List<Member> findUserRooms(@Param("userId") Long userId, @Param("status") RoomStatus status);
}
