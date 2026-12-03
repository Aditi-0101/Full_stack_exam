package com.syncroom.repository;

import com.syncroom.domain.entity.QueueItem;
import com.syncroom.domain.enums.QueueItemStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface QueueItemRepository extends JpaRepository<QueueItem, Long> {

    @Query("SELECT q FROM QueueItem q JOIN FETCH q.track JOIN FETCH q.addedBy WHERE q.room.id = :roomId AND q.status IN :statuses ORDER BY q.position ASC, q.id ASC")
    List<QueueItem> findByRoomIdAndStatusesWithDetails(@Param("roomId") Long roomId, @Param("statuses") List<QueueItemStatus> statuses);

    @Query("SELECT q FROM QueueItem q JOIN FETCH q.track JOIN FETCH q.addedBy WHERE q.room.id = :roomId AND q.status = :status ORDER BY q.position ASC, q.id ASC")
    List<QueueItem> findByRoomIdAndStatusOrderByPosition(@Param("roomId") Long roomId, @Param("status") QueueItemStatus status);

    Optional<QueueItem> findFirstByRoomIdAndStatusOrderByPositionAscIdAsc(Long roomId, QueueItemStatus status);

    @Query("SELECT COALESCE(MAX(q.position), 0) FROM QueueItem q WHERE q.room.id = :roomId AND q.status = 'QUEUED'")
    int findMaxQueuedPosition(@Param("roomId") Long roomId);

    Optional<QueueItem> findByIdAndRoomId(Long id, Long roomId);
}
