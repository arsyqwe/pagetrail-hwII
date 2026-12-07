package com.group6.pagetrail.api.dto;

import com.group6.pagetrail.data.entity.Reservation;

import java.time.Instant;

public record ReservationDto(Long id, Long memberId, String memberName, Long bookId, String bookTitle,
                             String status, String holdBarcode, Instant holdExpiresAt, Instant createdAt) {
    public static ReservationDto from(Reservation r) {
        return new ReservationDto(r.getId(), r.getMember().getId(), r.getMember().getFullName(), r.getBook().getId(),
                r.getBook().getTitle(), r.getStatus().name(),
                r.getHoldCopy() == null ? null : r.getHoldCopy().getBarcode(), r.getHoldExpiresAt(), r.getCreatedAt());
    }
}
