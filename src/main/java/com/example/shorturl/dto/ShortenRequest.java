package com.example.shorturl.dto;

import java.time.LocalDateTime;

public record ShortenRequest(String originalUrl, LocalDateTime expiresAt) {}
