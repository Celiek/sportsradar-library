package com.scoreboard;

import java.util.*;

public final class InMemoryScoreboard implements Scoreboard {
    private final Map<UUID, Match> matches = new HashMap<>();
    private final Object lock = new Object();
    private long startSequence = 0;

    private static final Comparator<Match> SUMMARY_ORDER =
            Comparator.comparingLong(Match::totalScore)
                    .thenComparingLong(Match::startOrder)
                    .reversed();

    @Override
    public UUID startMatch(String homeTeam, String awayTeam) {

        synchronized(lock) {
            UUID matchId;

            do{
                matchId = UUID.randomUUID();
            } while(matches.containsKey(matchId));

            long nextOrder = Math.incrementExact(startSequence);

            Match match = new Match(
                    matchId,homeTeam,awayTeam,new Score(0,0),nextOrder
            );

            validateTeamAvailability(match.homeTeam());
            validateTeamAvailability(match.awayTeam());

            matches.put(matchId, match);

            startSequence = nextOrder;

            return matchId;
        }
    }


    @Override
    public void updateScore(UUID matchId, int homeScore, int awayScore) {
        Objects.requireNonNull(matchId,"MatchId cannot be null!");
        Score newScore = new Score(homeScore,awayScore);

        synchronized (lock) {
            Match currentMatch = requireMatch(matchId);
            Match updatedMatch = currentMatch.withScore(newScore);
            matches.put(matchId,updatedMatch);
        }
    }


    @Override
    public void finishMatch(UUID matchId) {
        Objects.requireNonNull(matchId,"MatchId cannot be null!!!");

        synchronized (lock){
            Match removedMatch = matches.remove(matchId);

            if(removedMatch == null){
                throw new NoSuchElementException("Match not found !!!" + matchId);
            }
        }

    }

    @Override
    public List<Match> getSummary() {
        List<Match> snapshot;

        synchronized (lock){
            snapshot = new ArrayList<>(matches.values());
        }
        snapshot.sort(SUMMARY_ORDER);

        return List.copyOf(snapshot);
    }

    @Override
    public Optional<Match> findMatchByTeam(String teamName) {

        String cleanedName = Match.cleanTeamName(teamName);

        synchronized (lock) {

            return matches.values()
                    .stream()
                    .filter(match -> match.hasTeam(cleanedName))
                    .findFirst();
        }
    }

    private Match requireMatch(UUID matchId) {
        Match match = matches.get(matchId);

        if(match == null){
            throw new NoSuchElementException("Match not found: "+matchId);
        }
        return match;
    }

    private void validateTeamAvailability(String teamName) {
        boolean teamAlreadyPlaying = matches.values()
                .stream()
                .anyMatch(match -> match.hasTeam(teamName));

        if(teamAlreadyPlaying) {
            throw new IllegalStateException("Team is already playing !!!" +teamName);
        }
    }
}
