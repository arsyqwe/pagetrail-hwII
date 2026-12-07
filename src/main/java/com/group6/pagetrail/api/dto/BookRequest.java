package com.group6.pagetrail.api.dto;

import jakarta.validation.constraints.*;

public record BookRequest(
        @NotBlank(message = "ISBN is required")
        @Pattern(regexp = "^(97[89])?\\d{9}[\\dX]$", message = "ISBN must be a valid ISBN-10 or ISBN-13 (digits only)")
        String isbn,
        @NotBlank(message = "Title is required") @Size(max = 200) String title,
        @NotBlank(message = "Author is required") @Size(max = 120) String author,
        @Size(max = 60) String genre,
        @Min(value = 1450, message = "Published year must be after 1450") @Max(value = 2100) Integer publishedYear,
        @Min(value = 0, message = "Initial copies cannot be negative") @Max(value = 20) Integer initialCopies) { }
