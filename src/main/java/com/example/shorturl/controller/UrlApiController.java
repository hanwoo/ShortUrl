package com.example.shorturl.controller;

import com.example.shorturl.dto.ShortenRequest;
import com.example.shorturl.dto.ShortenResponse;
import com.example.shorturl.service.UrlService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
public class UrlApiController {

    private final UrlService urlService;

    public UrlApiController(UrlService urlService) {
        this.urlService = urlService;
    }

    @PostMapping("/api/urls")
    @ResponseStatus(HttpStatus.CREATED)
    public ShortenResponse shorten(@RequestBody ShortenRequest request) {
        return urlService.shorten(request);
    }

    @GetMapping("/api/urls/{code}")
    public ShortenResponse getUrl(@PathVariable String code) {
        return urlService.resolve(code);
    }

    @DeleteMapping("/api/urls/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUrl(@PathVariable String code) {
        urlService.delete(code);
    }

    @GetMapping("/{code}")
    public ResponseEntity<Void> redirect(@PathVariable String code) {
        ShortenResponse response = urlService.resolve(code);
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(response.originalUrl()))
                .build();
    }
}
