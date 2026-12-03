package com.syncroom.repository;

import com.syncroom.domain.entity.PlaybackState;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface PlaybackStateRepository extends JpaRepository<PlaybackState, Long> {

    Optional<PlaybackState> findByRoomId(Long roomId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PlaybackState p WHERE p.room.id = :roomId")
    Optional<PlaybackState> findByRoomIdForUpdate(@Param("roomId") Long roomId);

    @Query("SELECT p FROM PlaybackState p LEFT JOIN FETCH p.currentTrack LEFT JOIN FETCH p.currentQueueItem WHERE p.room.id = :roomId")
    Optional<PlaybackState> findByRoomIdWithTrack(@Param("roomId") Long roomId);
}
