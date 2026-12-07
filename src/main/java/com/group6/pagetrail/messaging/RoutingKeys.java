package com.group6.pagetrail.messaging;

/** All routing keys published to the "library.events" topic exchange. */
public final class RoutingKeys {
    public static final String BOOK_CREATED = "book.created";
    public static final String COPY_ADDED = "copy.added";
    public static final String LOAN_CREATED = "loan.created";
    public static final String LOAN_RENEWED = "loan.renewed";
    public static final String LOAN_RETURNED = "loan.returned";
    public static final String LOAN_DUE_SOON = "loan.due-soon";
    public static final String LOAN_OVERDUE = "loan.overdue";
    public static final String RESERVATION_CREATED = "reservation.created";
    public static final String RESERVATION_READY = "reservation.ready";
    public static final String RESERVATION_FULFILLED = "reservation.fulfilled";
    public static final String RESERVATION_CANCELLED = "reservation.cancelled";
    public static final String RESERVATION_EXPIRED = "reservation.expired";
    public static final String COPY_SHELVED = "copy.shelved";
    public static final String MEMBER_JOINED = "member.joined";
    public static final String MEMBER_TIER_CHANGED = "member.tier-changed";

    private RoutingKeys() { }
}
