package com.group6.pagetrail.data.entity;

public enum LoanStatus {
    /** The member has the book and the due date has not passed. */
    ACTIVE,
    /** The due date has passed and the book is still not returned. */
    OVERDUE,
    /** The book was returned; the loan is closed. */
    RETURNED
}
