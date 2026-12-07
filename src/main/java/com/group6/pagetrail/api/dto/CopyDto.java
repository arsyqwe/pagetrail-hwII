package com.group6.pagetrail.api.dto;

import com.group6.pagetrail.data.entity.BookCopy;

public record CopyDto(Long id, String barcode, String status, int timesBorrowed) {
    public static CopyDto from(BookCopy c) {
        return new CopyDto(c.getId(), c.getBarcode(), c.getStatus().name(), c.getTimesBorrowed());
    }
}
