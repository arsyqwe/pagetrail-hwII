package com.group6.pagetrail.api.dto;

import com.group6.pagetrail.data.entity.Loan;

import java.math.BigDecimal;
import java.time.Instant;

public record LoanDto(Long id, Long memberId, String memberName, Long bookId, String bookTitle, Long copyId,
                      String barcode, Instant loanedAt, Instant dueAt, Instant returnedAt, String status,
                      int renewCount, BigDecimal fine) {
    public static LoanDto from(Loan l) {
        return new LoanDto(l.getId(), l.getMember().getId(), l.getMember().getFullName(),
                l.getCopy().getBook().getId(), l.getCopy().getBook().getTitle(), l.getCopy().getId(),
                l.getCopy().getBarcode(), l.getLoanedAt(), l.getDueAt(), l.getReturnedAt(), l.getStatus().name(),
                l.getRenewCount(), l.getFine());
    }
}
