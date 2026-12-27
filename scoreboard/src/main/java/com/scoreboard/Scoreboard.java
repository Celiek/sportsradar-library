package com.scoreboard;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface Scoreboard {
    UUID startMatch(String homeTeam, String awayTeam);
    void updateScore(UUID matchId, int homeScore, int awayScore);
    void finishMatch(UUID matchId);
    List<Match> getSummary();
    Optional<Match> findMatchByTeam(String teamName);
}
