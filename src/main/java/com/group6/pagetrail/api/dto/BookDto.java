package com.group6.pagetrail.api.dto;

import java.util.List;

public record BookDto(Long id, String isbn, String title, String author, String genre, Integer publishedYear,
                      long totalCopies, long availableCopies, long waitlistLength, List<CopyDto> copies) { }
