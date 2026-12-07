package com.group6.pagetrail.data.entity;

public enum ReservationStatus {
    /** The member is in the waitlist. */
    WAITING,
    /** A copy is held for the member until holdExpiresAt. */
    READY,
    /** The member borrowed the book; the reservation is closed. */
    FULFILLED,
    /** The member left the waitlist. */
    CANCELLED,
    /** The member did not pick up the held copy in time. */
    EXPIRED
}
