package com.scoreboard;

import org.junit.Before;
import org.junit.Test;

import java.util.*;
import java.util.concurrent.*;

import static org.junit.Assert.*;

public class ScoreboardTest  {

    private Scoreboard scoreboard;

    @Before
    public void setUp() {
        scoreboard = new InMemoryScoreboard();
    }


    @Test
    public void shouldReturnEmptySummaryForNewScoreboard() {
        assertTrue(scoreboard.getSummary().isEmpty());
    }


    @Test
    public void shouldStartMatchesConcurrently() throws Exception{
        Scoreboard scoreboard = new InMemoryScoreboard();

        int matchCount = 100;

        ExecutorService executor = Executors.newFixedThreadPool(8);
        CountDownLatch startSignal = new CountDownLatch(1);

        try{
            List<Future<UUID>> futures = new ArrayList<>();
            for (int i = 0; i < matchCount; i++) {
                int index = i;
                futures.add(executor.submit(() -> {
                    startSignal.await();
                    return scoreboard.startMatch("Home-"+index,"away-"+index);
                }));
            }
            startSignal.countDown();
            Set<UUID> identifiers = new HashSet<>();

            for(Future<UUID> future : futures) {
                identifiers.add(future.get(5, TimeUnit.SECONDS));
            }
            List<Match> summary = scoreboard.getSummary();

            assertEquals(matchCount, identifiers.size());
            assertEquals(matchCount, summary.size());

            for (int i = 0; i < matchCount; i++) {

                assertEquals(
                        matchCount - i,
                        summary.get(i).startOrder()
                );

                assertEquals(
                        new Score(0, 0),
                        summary.get(i).score()
                );
            }

        } finally {
            executor.shutdownNow();
        }
    }


    @Test
    public void shouldPreventTeamFromPlayingTwoMatchesConcurrently()
            throws Exception {

        Scoreboard scoreboard = new InMemoryScoreboard();

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch startSignal = new CountDownLatch(1);

        try {

            Future<Boolean> first = executor.submit(() -> {

                startSignal.await();

                try {
                    scoreboard.startMatch("Polska", "Francja");
                    return true;

                } catch (IllegalStateException exception) {
                    return false;
                }
            });

            Future<Boolean> second = executor.submit(() -> {

                startSignal.await();

                try {
                    scoreboard.startMatch("Polska", "Niemcy");
                    return true;

                } catch (IllegalStateException exception) {
                    return false;
                }
            });

            startSignal.countDown();

            boolean firstResult =
                    first.get(5, TimeUnit.SECONDS);

            boolean secondResult =
                    second.get(5, TimeUnit.SECONDS);

            assertTrue(firstResult ^ secondResult);

            assertEquals(1, scoreboard.getSummary().size());

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    public void shouldReturnSummaryInOrderOfTotalScoreAndMostRecentStart() {

        Scoreboard scoreboard = new InMemoryScoreboard();

        UUID mexico = scoreboard.startMatch("Mexico", "Canada");
        UUID spain = scoreboard.startMatch("Spain", "Brazil");
        UUID germany = scoreboard.startMatch("Germany", "France");
        UUID uruguay = scoreboard.startMatch("Uruguay", "Italy");
        UUID argentina = scoreboard.startMatch("Argentina", "Australia");

        scoreboard.updateScore(mexico, 0, 5);
        scoreboard.updateScore(spain, 10, 2);
        scoreboard.updateScore(germany, 2, 2);
        scoreboard.updateScore(uruguay, 6, 6);
        scoreboard.updateScore(argentina, 3, 1);

        List<Match> summary = scoreboard.getSummary();

        List<Match> expected = List.of(
                new Match(uruguay, "Uruguay", "Italy", new Score(6, 6), 4),
                new Match(spain, "Spain", "Brazil", new Score(10, 2), 2),
                new Match(mexico, "Mexico", "Canada", new Score(0, 5), 1),
                new Match(argentina, "Argentina", "Australia", new Score(3, 1), 5),
                new Match(germany, "Germany", "France", new Score(2, 2), 3)
        );

        assertEquals(expected, summary);
    }

    public @Test
    void shouldUseStartOrderInsteadOfLastUpdateOrder() {

        Scoreboard scoreboard = new InMemoryScoreboard();

        UUID firstMatch = scoreboard.startMatch("Poland", "France");
        UUID secondMatch = scoreboard.startMatch("Germany", "Italy");

        scoreboard.updateScore(secondMatch, 2, 2);
        scoreboard.updateScore(firstMatch, 3, 1);

        List<Match> summary = scoreboard.getSummary();

        assertEquals(
                List.of(secondMatch, firstMatch),
                summary.stream()
                        .map(Match::id)
                        .toList()
        );
    }


    @Test
    public void shouldStoreTeamsAndInitialZeroScore() {
        UUID id = scoreboard.startMatch("Poland", "France");

        List<Match> summary = scoreboard.getSummary();

        assertNotNull(id);
        assertNotNull(id);
        assertEquals(1, summary.size());
        Match match = summary.get(0);
        assertEquals(id, match.id());
        assertEquals("Poland", match.homeTeam());
        assertEquals("France", match.awayTeam());
        assertEquals(new Score(0, 0), match.score());
    }

    @Test
    public void shouldStartIndependentMatchesWithDistinctIds() {
        UUID first = scoreboard.startMatch("Poland", "France");
        UUID second = scoreboard.startMatch("Germany", "Italy");

        assertNotEquals(first, second);
        assertEquals(2, scoreboard.getSummary().size());
        assertTrue(scoreboard.getSummary().stream()
                .anyMatch(match -> match.id().equals(first)));
        assertTrue(scoreboard.getSummary().stream()
                .anyMatch(match -> match.id().equals(second)));
    }

    @Test
    public void shouldKeepScoreboardInstancesIndependent() {
        Scoreboard other = new InMemoryScoreboard();

        UUID first = scoreboard.startMatch("Poland", "France");
        other.startMatch("Poland", "France");

        scoreboard.updateScore(first, 3, 1);

        assertEquals(new Score(3, 1), scoreboard.getSummary().get(0).score());
        assertEquals(new Score(0, 0), other.getSummary().get(0).score());
    }

    @Test
    public void shouldStripLeadingAndTrailingWhitespaceFromTeamNames() {
        scoreboard.startMatch("  Poland  ", "\tFrance\n");

        Match match = scoreboard.getSummary().get(0);

        assertEquals("Poland", match.homeTeam());
        assertEquals("France", match.awayTeam());
    }

    @Test
    public void shouldRejectNullTeamNames() {
        assertThrows(IllegalArgumentException.class,
                () -> scoreboard.startMatch(null, "France"));
        assertThrows(IllegalArgumentException.class,
                () -> scoreboard.startMatch("Poland", null));

        assertTrue(scoreboard.getSummary().isEmpty());
    }

    @Test
    public void shouldRejectEmptyAndBlankTeamNames() {
        for (String invalidName : List.of("", " ", "\t\n")) {
            assertThrows(IllegalArgumentException.class,
                    () -> scoreboard.startMatch(invalidName, "France"));
            assertThrows(IllegalArgumentException.class,
                    () -> scoreboard.startMatch("Poland", invalidName));
        }

        assertTrue(scoreboard.getSummary().isEmpty());
    }

    @Test
    public void shouldRejectTeamPlayingAgainstItself() {
        assertThrows(IllegalArgumentException.class,
                () -> scoreboard.startMatch("Poland", "Poland"));
        assertThrows(IllegalArgumentException.class,
                () -> scoreboard.startMatch("Poland", " POLAND "));

        assertTrue(scoreboard.getSummary().isEmpty());
    }

    @Test
    public void shouldRejectTeamAlreadyPlayingEvenWhenHomeAndAwayRolesChange() {
        scoreboard.startMatch("Poland", "France");
        List<Match> before = scoreboard.getSummary();

        assertThrows(IllegalStateException.class,
                () -> scoreboard.startMatch("Germany", "Poland"));
        assertThrows(IllegalStateException.class,
                () -> scoreboard.startMatch("France", "Italy"));
        assertThrows(IllegalStateException.class,
                () -> scoreboard.startMatch("France", "Poland"));

        assertEquals(before, scoreboard.getSummary());
    }

    @Test
    public void shouldUpdateScoreForOnlyTheSpecifiedMatch() {
        UUID first = scoreboard.startMatch("Poland", "France");
        UUID second = scoreboard.startMatch("Germany", "Italy");

        scoreboard.updateScore(first, 2, 1);

        List<Match> summary = scoreboard.getSummary();
        assertEquals(2, summary.size());
        assertEquals(first, summary.get(0).id());
        assertEquals(new Score(2, 1), summary.get(0).score());
        assertEquals(second, summary.get(1).id());
        assertEquals(new Score(0, 0), summary.get(1).score());
    }

    @Test
    public void shouldReplaceScoreInsteadOfAddingGoals() {
        UUID id = scoreboard.startMatch("Poland", "France");

        scoreboard.updateScore(id, 2, 1);
        scoreboard.updateScore(id, 3, 2);

        assertEquals(new Score(3, 2), scoreboard.getSummary().get(0).score());
    }

    @Test
    public void shouldAllowScoreCorrectionsIncludingZero() {
        UUID id = scoreboard.startMatch("Poland", "France");
        scoreboard.updateScore(id, 4, 2);

        scoreboard.updateScore(id, 3, 1);

        assertEquals(new Score(3, 1), scoreboard.getSummary().get(0).score());

        scoreboard.updateScore(id, 0, 0);

        assertEquals(new Score(0, 0), scoreboard.getSummary().get(0).score());
    }

    @Test
    public void shouldRejectNegativeHomeOrAwayScoreWithoutChangingState() {
        UUID id = scoreboard.startMatch("Poland", "France");
        scoreboard.updateScore(id, 2, 1);
        List<Match> before = scoreboard.getSummary();

        assertThrows(IllegalArgumentException.class,
                () -> scoreboard.updateScore(id, -1, 0));
        assertEquals(before, scoreboard.getSummary());

        assertThrows(IllegalArgumentException.class,
                () -> scoreboard.updateScore(id, 0, -1));
        assertEquals(before, scoreboard.getSummary());
    }

    @Test
    public void shouldRejectScoreUpdateForUnknownMatch() {
        UUID existing = scoreboard.startMatch("Poland", "France");
        UUID unknown = new UUID(existing.getMostSignificantBits(),
                existing.getLeastSignificantBits() ^ 1L);
        List<Match> before = scoreboard.getSummary();

        assertThrows(NoSuchElementException.class,
                () -> scoreboard.updateScore(unknown, 2, 1));

        assertEquals(before, scoreboard.getSummary());
    }

    @Test
    public void shouldRejectNullMatchIdWithoutChangingState() {
        scoreboard.startMatch("Poland", "France");
        List<Match> before = scoreboard.getSummary();

        assertThrows(NullPointerException.class,
                () -> scoreboard.updateScore(null, 2, 1));
        assertThrows(NullPointerException.class,
                () -> scoreboard.finishMatch(null));

        assertEquals(before, scoreboard.getSummary());
    }

    @Test
    public void shouldRemoveOnlyFinishedMatch() {
        UUID finished = scoreboard.startMatch("Poland", "France");
        UUID active = scoreboard.startMatch("Germany", "Italy");
        scoreboard.updateScore(active, 3, 1);

        scoreboard.finishMatch(finished);

        List<Match> summary = scoreboard.getSummary();
        assertEquals(1, summary.size());
        assertEquals(active, summary.get(0).id());
        assertEquals(new Score(3, 1), summary.get(0).score());
    }

    @Test
    public void shouldReturnEmptySummaryAfterLastMatchFinishes() {
        UUID id = scoreboard.startMatch("Poland", "France");

        scoreboard.finishMatch(id);

        assertTrue(scoreboard.getSummary().isEmpty());
    }

    @Test
    public void shouldRejectFinishingUnknownMatch() {
        assertThrows(NoSuchElementException.class,
                () -> scoreboard.finishMatch(new UUID(0, 0)));

        assertTrue(scoreboard.getSummary().isEmpty());
    }

    @Test
    public void shouldRejectFinishingSameMatchTwice() {
        UUID id = scoreboard.startMatch("Poland", "France");
        scoreboard.finishMatch(id);

        assertThrows(NoSuchElementException.class,
                () -> scoreboard.finishMatch(id));

        assertTrue(scoreboard.getSummary().isEmpty());
    }

    @Test
    public void shouldRejectUpdatesToFinishedMatch() {
        UUID id = scoreboard.startMatch("Poland", "France");
        scoreboard.finishMatch(id);

        assertThrows(NoSuchElementException.class,
                () -> scoreboard.updateScore(id, 2, 1));

        assertTrue(scoreboard.getSummary().isEmpty());
    }

    @Test
    public void shouldReleaseBothTeamsWhenMatchFinishes() {
        UUID finished = scoreboard.startMatch("Poland", "France");

        scoreboard.finishMatch(finished);

        UUID first = scoreboard.startMatch("Germany", "Poland");
        UUID second = scoreboard.startMatch("France", "Italy");

        assertNotEquals(finished, first);
        assertNotEquals(finished, second);
        assertEquals(2, scoreboard.getSummary().size());
    }

    @Test
    public void shouldOrderScorelessMatchesFromNewestToOldest() {
        UUID first = scoreboard.startMatch("Poland", "France");
        UUID second = scoreboard.startMatch("Germany", "Italy");
        UUID third = scoreboard.startMatch("Spain", "Brazil");

        List<UUID> ids = scoreboard.getSummary().stream()
                .map(Match::id)
                .toList();

        assertEquals(List.of(third, second, first), ids);
    }

    @Test
    public void shouldReorderSummaryWhenScoreChanges() {
        UUID first = scoreboard.startMatch("Poland", "France");
        UUID second = scoreboard.startMatch("Germany", "Italy");
        scoreboard.updateScore(first, 4, 0);
        scoreboard.updateScore(second, 2, 0);

        assertEquals(first, scoreboard.getSummary().get(0).id());

        scoreboard.updateScore(second, 5, 0);

        assertEquals(second, scoreboard.getSummary().get(0).id());
    }

    @Test
    public void shouldNotOverflowWhenSortingLargeScores() {
        UUID large = scoreboard.startMatch("Poland", "France");
        UUID small = scoreboard.startMatch("Germany", "Italy");

        scoreboard.updateScore(large, Integer.MAX_VALUE, Integer.MAX_VALUE);
        scoreboard.updateScore(small, 1, 0);

        List<Match> summary = scoreboard.getSummary();

        assertEquals(large, summary.get(0).id());
        assertEquals(2L * Integer.MAX_VALUE, summary.get(0).totalScore());
        assertEquals(small, summary.get(1).id());
    }

    @Test
    public void shouldReturnUnmodifiableSummary() {
        scoreboard.startMatch("Poland", "France");
        List<Match> summary = scoreboard.getSummary();

        assertThrows(UnsupportedOperationException.class, summary::clear);

        assertEquals(1, scoreboard.getSummary().size());
    }

    @Test
    public void shouldUpdateIndependentMatchesConcurrently() throws Exception {
        int count = 20;
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ids.add(scoreboard.startMatch("Home-" + i, "Away-" + i));
        }

        ExecutorService executor = Executors.newFixedThreadPool(4);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < count; i++) {
                final int index = i;
                futures.add(executor.submit(() -> {
                    start.await();
                    scoreboard.updateScore(ids.get(index), index + 1, 0);
                    return null;
                }));
            }

            start.countDown();
            for (Future<?> future : futures) {
                future.get(5, TimeUnit.SECONDS);
            }

            List<Match> summary = scoreboard.getSummary();
            assertEquals(count, summary.size());
            for (int i = 0; i < count; i++) {
                Match expected = summary.get(i);
                assertEquals(ids.get(count - 1 - i), expected.id());
                assertEquals(new Score(count - i, 0), expected.score());
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    public void shouldNotResurrectMatchWhenUpdateRacesWithFinish() throws Exception {
        UUID id = scoreboard.startMatch("Poland", "France");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<?> update = executor.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    scoreboard.updateScore(id, 2, 1);
                } catch (NoSuchElementException expected) {

                }
                return null;
            });

            Future<?> finish = executor.submit(() -> {
                ready.countDown();
                start.await();
                scoreboard.finishMatch(id);
                return null;
            });

            assertTrue("Workers did not become ready in time",
                    ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            update.get(5, TimeUnit.SECONDS);
            finish.get(5, TimeUnit.SECONDS);

            assertTrue(scoreboard.getSummary().isEmpty());
            assertThrows(NoSuchElementException.class,
                    () -> scoreboard.updateScore(id, 3, 1));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    public void shouldReturnConsistentScoreDuringConcurrentUpdates() throws Exception {
        UUID id = scoreboard.startMatch("Poland", "France");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<?> writer = executor.submit(() -> {
                ready.countDown();
                start.await();
                for (int i = 1; i <= 500; i++) {
                    scoreboard.updateScore(id, i, i);
                }
                return null;
            });

            Future<?> reader = executor.submit(() -> {
                ready.countDown();
                start.await();
                for (int i = 0; i < 500; i++) {
                    List<Match> summary = scoreboard.getSummary();
                    assertEquals(1, summary.size());
                    Match match = summary.get(0);
                    assertEquals(id, match.id());
                    assertEquals(match.score().home(), match.score().away());
                }
                return null;
            });

            assertTrue("Workers did not become ready in time",
                    ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            writer.get(5, TimeUnit.SECONDS);
            reader.get(5, TimeUnit.SECONDS);

            assertEquals(new Score(500, 500),
                    scoreboard.getSummary().get(0).score());
        } finally {
            executor.shutdownNow();
        }
    }
}