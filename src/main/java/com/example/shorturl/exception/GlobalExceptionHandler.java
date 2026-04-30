package com.example.shorturl.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(UrlNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> handleNotFound(UrlNotFoundException e) {
        return Map.of("error", e.getMessage());
    }

    @ExceptionHandler(UrlExpiredException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> handleExpired(UrlExpiredException e) {
        return Map.of("error", e.getMessage());
    }

    @ExceptionHandler(InvalidUrlException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleInvalidUrl(InvalidUrlException e) {
        return Map.of("error", e.getMessage());
    }

    @ExceptionHandler(CodeGenerationException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Map<String, String> handleCodeGeneration(CodeGenerationException e) {
        return Map.of("error", e.getMessage());
    }
}
