package com.scoreboard;


import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public record Match(
        UUID id,
        String homeTeam,
        String awayTeam,
        Score score,
        long startOrder
) {

    public Match {
        Objects.requireNonNull(id, "Match ID cannot be null");
        Objects.requireNonNull(score, "Score cannot be null");

        homeTeam = cleanTeamName(homeTeam);
        awayTeam = cleanTeamName(awayTeam);

        if (teamKey(homeTeam).equals(teamKey(awayTeam))) {
            throw new IllegalArgumentException(
                    "A team cannot play against itself"
            );
        }

        if (startOrder <= 0) {
            throw new IllegalArgumentException(
                    "Start order must be positive"
            );
        }
    }

    public long totalScore() {
        return score.total();
    }

    Match withScore(Score newScore) {
        return new Match(
                id,
                homeTeam,
                awayTeam,
                newScore,
                startOrder
        );
    }

    boolean hasTeam(String teamName) {
        String key = teamKey(teamName);

        return teamKey(homeTeam).equals(key)
                || teamKey(awayTeam).equals(key);
    }

    static String cleanTeamName(String teamName) {
        if (teamName == null || teamName.isBlank()) {
            throw new IllegalArgumentException(
                    "Team name cannot be null or blank"
            );
        }

        return teamName.strip();
    }

    private static String teamKey(String teamName) {
        return cleanTeamName(teamName)
                .toLowerCase(Locale.ROOT);
    }
}
