package com.pulsearena.prototype;

import java.util.Random;

final class CoreRush {
    static final long DURATION = 90_000;
    static final int COLUMNS = 3;
    static final int ROWS = 4;

    private final Random random;
    int cell;
    int score;
    int streak;
    int hits;
    int misses;
    int lastAward;
    long spawnedAt;
    long targetLifetime;

    CoreRush(long seed) {
        random = new Random(seed);
        cell = -1;
        spawn(0);
    }

    void advance(long elapsed) {
        if (elapsed < DURATION && elapsed - spawnedAt >= targetLifetime) {
            streak = 0;
            spawn(elapsed);
        }
    }

    boolean tap(int selectedCell, long elapsed) {
        if (elapsed >= DURATION) return false;
        if (elapsed - spawnedAt >= targetLifetime) {
            advance(elapsed);
            return false;
        }
        if (selectedCell != cell) {
            misses++;
            streak = 0;
            return false;
        }
        hits++;
        streak++;
        lastAward = 100 + 25 * Math.min(streak - 1, 8);
        score += lastAward;
        spawn(elapsed);
        return true;
    }

    int phase(long elapsed) {
        return (int) Math.min(3, 1 + elapsed / 30_000);
    }

    private void spawn(long elapsed) {
        int count = COLUMNS * ROWS;
        cell = cell < 0 ? random.nextInt(count) : (cell + 1 + random.nextInt(count - 1)) % count;
        spawnedAt = elapsed;
        targetLifetime = 2_000 - 400 * (phase(elapsed) - 1);
    }
}
