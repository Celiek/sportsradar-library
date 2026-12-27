package com.scoreboard;

import org.junit.Test;

import java.util.*;
import java.util.concurrent.*;

import static org.junit.Assert.assertEquals;

public class ScoreboardTest  {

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


    public void testUpdateScore() {
    }

    public void testFinishMatch() {
    }

    public void testGetSummary() {
    }

    public void testFindMatchByTeam() {
    }
}