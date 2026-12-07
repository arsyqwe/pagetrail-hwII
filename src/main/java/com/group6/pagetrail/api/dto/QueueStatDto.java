package com.group6.pagetrail.api.dto;

public record QueueStatDto(String queue, long messages, long consumers, boolean reachable) { }
