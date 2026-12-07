package com.group6.pagetrail.data.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** A library member. Their tier (and so their loan limit) follows from the trust score. */
@Entity
@Table(name = "members")
public class Member {

    public static final int INITIAL_TRUST = 50;
    public static final int MIN_TRUST_SCORE = 0;
    public static final int MAX_TRUST_SCORE = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(nullable = false, unique = true, length = 160)
    private String email;

    @Column(name = "trust_score", nullable = false)
    private int trustScore;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    /** Optimistic locking (see {@link BookCopy}). */
    @Version
    private Long version;

    /** Required by Hibernate. */
    protected Member() { }

    /** New members start with a trust score of 50 (SILVER tier). */
    public Member(String fullName, String email) {
        this(fullName, email, INITIAL_TRUST);
    }

    public Member(String fullName, String email, int trustScore) {
        this.fullName = fullName;
        this.email = email;
        this.trustScore = clamp(trustScore);
        this.joinedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    /** Derived from the trust score, never stored. */
    public Tier getTier() { return Tier.fromScore(trustScore); }

    /** Sets the trust score, always kept between 0 and 100 (e.g. 98 + 5 is stored as 100). */
    public void setTrustScore(int trustScore) {
        this.trustScore = clamp(trustScore);
    }

    private static int clamp(int score) {
        return Math.max(MIN_TRUST_SCORE, Math.min(MAX_TRUST_SCORE, score));
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public int getTrustScore() { return trustScore; }
    public boolean isActive() { return active; }
    public Instant getJoinedAt() { return joinedAt; }
    public Long getVersion() { return version; }

    public void setFullName(String fullName) { this.fullName = fullName; }
    public void setActive(boolean active) { this.active = active; }
}
