package com.syncroom.dto.vote;

public record VoteStatusDto(
    Long roomId,
    Long trackId,
    long votingRound,
    long currentVotes,
    long requiredVotes,
    long eligibleVoters,
    int thresholdPercent,
    boolean userHasVoted,
    boolean skipped
) {}
