package com.group6.pagetrail.data.entity;

/** Where a physical copy of a book is right now. */
public enum CopyStatus {
    /** On the shelf, can be borrowed. */
    AVAILABLE,
    /** Borrowed by a member. */
    ON_LOAN,
    /** Just returned or newly added: the waitlist consumer decides where it goes next. */
    SHELVING,
    /** Put aside for the first member in the waitlist. */
    ON_HOLD
}
