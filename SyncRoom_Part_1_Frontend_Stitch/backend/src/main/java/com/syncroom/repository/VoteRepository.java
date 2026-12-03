package com.syncroom.repository;

import com.syncroom.domain.entity.Vote;
import com.syncroom.domain.enums.VoteType;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface VoteRepository extends JpaRepository<Vote, Long> {

    boolean existsByRoomIdAndTrackIdAndVotingRoundAndUserId(Long roomId, Long trackId, long votingRound, Long userId);

    long countByRoomIdAndTrackIdAndVotingRoundAndVoteType(Long roomId, Long trackId, long votingRound, VoteType voteType);

    List<Vote> findByRoomIdAndTrackIdAndVotingRound(Long roomId, Long trackId, long votingRound);
}
