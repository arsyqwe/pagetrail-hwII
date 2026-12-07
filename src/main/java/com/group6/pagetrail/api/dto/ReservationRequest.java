package com.group6.pagetrail.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ReservationRequest(@NotNull(message = "memberId is required") @Positive Long memberId,
                                 @NotNull(message = "bookId is required") @Positive Long bookId) { }
