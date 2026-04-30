package com.example.shorturl.dto;

import java.time.LocalDateTime;

public record ShortenResponse(
        String code,
        String shortUrl,
        String originalUrl,
        LocalDateTime expiresAt
) {}
