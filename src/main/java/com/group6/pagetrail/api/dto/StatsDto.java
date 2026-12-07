package com.group6.pagetrail.api.dto;

public record StatsDto(long books, long copies, long availableCopies, long members, long activeLoans,
                       long overdueLoans, long waitingReservations, long readyHolds, long liveClients,
                       long secondsPerDay) { }
