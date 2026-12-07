package com.group6.pagetrail.api.dto;

import java.util.List;

/** "Book Passport": the full life story of one physical copy. */
public record PassportDto(CopyDto copy, Long bookId, String bookTitle, String author,
                          int distinctReaders, long totalDaysOnLoan, List<LoanDto> loans, List<EventDto> journey) { }
