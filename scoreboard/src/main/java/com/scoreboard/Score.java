package com.scoreboard;

public record Score(int home, int away) {

    public Score{
        if(home < 0 || away < 0){
            throw new IllegalArgumentException("Scores cannot be negative");
        }
    }

    public long total() {
        return (long) home + away;
    }
}
