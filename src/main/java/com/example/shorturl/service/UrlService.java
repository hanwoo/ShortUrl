package com.example.shorturl.service;

import com.example.shorturl.dto.ShortenRequest;
import com.example.shorturl.dto.ShortenResponse;
import com.example.shorturl.entity.ShortUrl;
import com.example.shorturl.exception.CodeGenerationException;
import com.example.shorturl.exception.InvalidUrlException;
import com.example.shorturl.exception.UrlExpiredException;
import com.example.shorturl.exception.UrlNotFoundException;
import com.example.shorturl.repository.UrlRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class UrlService {

    private static final String BASE62 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final int CODE_LENGTH = 7;
    private static final int MAX_RETRIES = 5;

    private final UrlRepository urlRepository;
    private final String baseUrl;
    private final SecureRandom random = new SecureRandom();

    public UrlService(UrlRepository urlRepository, @Value("${app.base-url}") String baseUrl) {
        this.urlRepository = urlRepository;
        this.baseUrl = baseUrl;
    }

    public String generateCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(BASE62.charAt(random.nextInt(BASE62.length())));
        }
        return sb.toString();
    }

    @Transactional
    public ShortenResponse shorten(ShortenRequest request) {
        validateUrl(request.originalUrl());
        if (request.expiresAt() != null && request.expiresAt().isBefore(LocalDateTime.now())) {
            throw new InvalidUrlException("Expiry date must be in the future");
        }
        String code = null;
        for (int i = 0; i < MAX_RETRIES; i++) {
            String candidate = generateCode();
            if (urlRepository.findByCode(candidate).isEmpty()) {
                code = candidate;
                break;
            }
        }
        if (code == null) {
            throw new CodeGenerationException("Failed to generate unique code");
        }
        ShortUrl shortUrl = new ShortUrl(code, request.originalUrl(), LocalDateTime.now(), request.expiresAt());
        urlRepository.save(shortUrl);
        return toResponse(shortUrl);
    }

    @Transactional(readOnly = true)
    public ShortenResponse resolve(String code) {
        ShortUrl shortUrl = urlRepository.findByCode(code)
                .orElseThrow(() -> new UrlNotFoundException("Not found"));
        if (shortUrl.isExpired()) {
            throw new UrlExpiredException("URL expired");
        }
        return toResponse(shortUrl);
    }

    @Transactional
    public void delete(String code) {
        ShortUrl shortUrl = urlRepository.findByCode(code)
                .orElseThrow(() -> new UrlNotFoundException("Not found"));
        urlRepository.delete(shortUrl);
    }

    @Transactional
    @Scheduled(cron = "0 0 0 * * *")
    public void deleteExpired() {
        urlRepository.deleteByExpiresAtBefore(LocalDateTime.now());
    }

    private ShortenResponse toResponse(ShortUrl shortUrl) {
        return new ShortenResponse(
                shortUrl.getCode(),
                baseUrl + "/" + shortUrl.getCode(),
                shortUrl.getOriginalUrl(),
                shortUrl.getExpiresAt()
        );
    }

    private void validateUrl(String url) {
        if (url == null || url.isBlank()) {
            throw new InvalidUrlException("Invalid URL");
        }
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
                throw new InvalidUrlException("Invalid URL");
            }
        } catch (URISyntaxException e) {
            throw new InvalidUrlException("Invalid URL");
        }
    }
}
