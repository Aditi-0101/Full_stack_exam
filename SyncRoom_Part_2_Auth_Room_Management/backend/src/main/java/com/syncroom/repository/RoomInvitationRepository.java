package com.syncroom.repository;

import com.syncroom.domain.entity.RoomInvitation;
import com.syncroom.domain.enums.InvitationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface RoomInvitationRepository extends JpaRepository<RoomInvitation, Long> {

    @Query("SELECT i FROM RoomInvitation i JOIN FETCH i.room r JOIN FETCH i.invitedBy WHERE i.inviteToken = :token")
    Optional<RoomInvitation> findByInviteTokenWithDetails(@Param("token") String token);

    @Query("SELECT i FROM RoomInvitation i JOIN FETCH i.room r JOIN FETCH i.invitedBy WHERE i.invitedUser.id = :userId AND i.status = :status AND i.expiresAt > :now ORDER BY i.createdAt DESC")
    List<RoomInvitation> findActiveForUser(@Param("userId") Long userId, @Param("status") InvitationStatus status, @Param("now") Instant now);
}
