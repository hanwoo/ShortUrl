package com.example.shorturl.exception;

public class UrlExpiredException extends RuntimeException {
    public UrlExpiredException(String message) { super(message); }
}
