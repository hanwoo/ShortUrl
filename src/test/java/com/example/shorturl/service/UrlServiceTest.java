package com.example.shorturl.service;

import com.example.shorturl.dto.ShortenRequest;
import com.example.shorturl.dto.ShortenResponse;
import com.example.shorturl.entity.ShortUrl;
import com.example.shorturl.exception.InvalidUrlException;
import com.example.shorturl.exception.UrlExpiredException;
import com.example.shorturl.exception.UrlNotFoundException;
import com.example.shorturl.repository.UrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;

@ExtendWith(MockitoExtension.class)
class UrlServiceTest {

    @Mock
    private UrlRepository urlRepository;

    private UrlService urlService;

    @BeforeEach
    void setUp() {
        urlService = new UrlService(urlRepository, "http://localhost:8080");
    }

    @Test
    void generateCode_returns7CharBase62() {
        String code = urlService.generateCode();
        assertThat(code).hasSize(7);
        assertThat(code).matches("[A-Za-z0-9]{7}");
    }

    @Test
    void generateCode_returnsDifferentCodesEachTime() {
        String code1 = urlService.generateCode();
        boolean anyDifferent = false;
        for (int i = 0; i < 10; i++) {
            if (!urlService.generateCode().equals(code1)) {
                anyDifferent = true;
                break;
            }
        }
        assertThat(anyDifferent).isTrue();
    }

    @Test
    void shorten_savesAndReturnsResponse() {
        given(urlRepository.findByCode(anyString())).willReturn(Optional.empty());
        given(urlRepository.save(any(ShortUrl.class))).willAnswer(inv -> inv.getArgument(0));

        ShortenRequest request = new ShortenRequest("https://example.com", null);
        ShortenResponse response = urlService.shorten(request);

        assertThat(response.originalUrl()).isEqualTo("https://example.com");
        assertThat(response.code()).hasSize(7);
        assertThat(response.shortUrl()).startsWith("http://localhost:8080/");
        assertThat(response.expiresAt()).isNull();
        then(urlRepository).should().save(any(ShortUrl.class));
    }

    @Test
    void shorten_withExpiry_setsExpiresAt() {
        given(urlRepository.findByCode(anyString())).willReturn(Optional.empty());
        given(urlRepository.save(any(ShortUrl.class))).willAnswer(inv -> inv.getArgument(0));

        LocalDateTime expiry = LocalDateTime.now().plusDays(7);
        ShortenRequest request = new ShortenRequest("https://example.com", expiry);
        ShortenResponse response = urlService.shorten(request);

        assertThat(response.expiresAt()).isEqualTo(expiry);
    }

    @Test
    void shorten_throwsInvalidUrlException_whenUrlIsInvalid() {
        ShortenRequest request = new ShortenRequest("not-a-url", null);
        assertThatThrownBy(() -> urlService.shorten(request))
                .isInstanceOf(InvalidUrlException.class)
                .hasMessage("Invalid URL");
    }

    @Test
    void resolve_returnsResponse_whenCodeExists() {
        ShortUrl shortUrl = new ShortUrl("abc1234", "https://example.com", LocalDateTime.now(), null);
        given(urlRepository.findByCode("abc1234")).willReturn(Optional.of(shortUrl));

        ShortenResponse response = urlService.resolve("abc1234");

        assertThat(response.code()).isEqualTo("abc1234");
        assertThat(response.originalUrl()).isEqualTo("https://example.com");
        assertThat(response.shortUrl()).isEqualTo("http://localhost:8080/abc1234");
    }

    @Test
    void resolve_throwsUrlNotFoundException_whenCodeNotFound() {
        given(urlRepository.findByCode("missing")).willReturn(Optional.empty());

        assertThatThrownBy(() -> urlService.resolve("missing"))
                .isInstanceOf(UrlNotFoundException.class)
                .hasMessage("Not found");
    }

    @Test
    void resolve_throwsUrlExpiredException_whenExpired() {
        ShortUrl expired = new ShortUrl("abc1234", "https://example.com",
                LocalDateTime.now().minusDays(2),
                LocalDateTime.now().minusDays(1));
        given(urlRepository.findByCode("abc1234")).willReturn(Optional.of(expired));

        assertThatThrownBy(() -> urlService.resolve("abc1234"))
                .isInstanceOf(UrlExpiredException.class)
                .hasMessage("URL expired");
    }

    @Test
    void delete_deletesEntity_whenCodeExists() {
        ShortUrl shortUrl = new ShortUrl("abc1234", "https://example.com", LocalDateTime.now(), null);
        given(urlRepository.findByCode("abc1234")).willReturn(Optional.of(shortUrl));

        urlService.delete("abc1234");

        then(urlRepository).should().delete(shortUrl);
    }

    @Test
    void delete_throwsUrlNotFoundException_whenCodeNotFound() {
        given(urlRepository.findByCode("missing")).willReturn(Optional.empty());

        assertThatThrownBy(() -> urlService.delete("missing"))
                .isInstanceOf(UrlNotFoundException.class);
    }

    @Test
    void deleteExpired_callsRepositoryWithCurrentTime() {
        urlService.deleteExpired();
        then(urlRepository).should().deleteByExpiresAtBefore(any(LocalDateTime.class));
    }
}
