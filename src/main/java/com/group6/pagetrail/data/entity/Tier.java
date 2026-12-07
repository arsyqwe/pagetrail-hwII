package com.group6.pagetrail.data.entity;

/**
 * Membership tier. It is not stored in the database: it is always derived from the member's trust score,
 * so it can never get out of sync with the score.
 *   BRONZE  0–39  → 1 book at a time
 *   SILVER 40–79  → 3 books
 *   GOLD   80–100 → 5 books
 */
public enum Tier {
    BRONZE(0, 1),
    SILVER(40, 3),
    GOLD(80, 5);

    private final int minScore;
    private final int loanLimit;

    Tier(int minScore, int loanLimit) {
        this.minScore = minScore;
        this.loanLimit = loanLimit;
    }

    /** Lowest trust score that belongs to this tier. */
    public int minScore() { return minScore; }

    /** How many books a member of this tier may hold at the same time. */
    public int loanLimit() { return loanLimit; }

    public static Tier fromScore(int trustScore) {
        if (trustScore >= GOLD.minScore) return GOLD;
        if (trustScore >= SILVER.minScore) return SILVER;
        return BRONZE;
    }
}
