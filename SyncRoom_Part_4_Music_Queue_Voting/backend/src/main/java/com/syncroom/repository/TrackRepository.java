package com.syncroom.repository;

import com.syncroom.domain.entity.Track;
import com.syncroom.domain.enums.TrackSourceType;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TrackRepository extends JpaRepository<Track, Long> {
    List<Track> findAllByOrderByCreatedAtDesc();
    List<Track> findBySourceTypeOrderByCreatedAtAsc(TrackSourceType sourceType);
}
