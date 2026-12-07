package com.group6.pagetrail.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MemberRequest(
        @NotBlank(message = "Full name is required") @Size(min = 3, max = 120) String fullName,
        @NotBlank(message = "Email is required") @Email(message = "Email format is invalid") @Size(max = 160) String email) { }
