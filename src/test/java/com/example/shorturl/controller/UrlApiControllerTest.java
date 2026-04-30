package com.example.shorturl.controller;

import com.example.shorturl.dto.ShortenRequest;
import com.example.shorturl.dto.ShortenResponse;
import com.example.shorturl.exception.GlobalExceptionHandler;
import com.example.shorturl.exception.UrlExpiredException;
import com.example.shorturl.exception.UrlNotFoundException;
import com.example.shorturl.service.UrlService;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class UrlApiControllerTest {

    @Mock
    private UrlService urlService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        UrlApiController controller = new UrlApiController(urlService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        objectMapper = new ObjectMapper();
    }

    @Test
    void postApiUrls_returns201_withResponse() throws Exception {
        ShortenResponse response = new ShortenResponse("abc1234", "http://localhost:8080/abc1234", "https://example.com", null);
        given(urlService.shorten(any(ShortenRequest.class))).willReturn(response);

        ShortenRequest request = new ShortenRequest("https://example.com", null);
        mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("abc1234"))
                .andExpect(jsonPath("$.shortUrl").value("http://localhost:8080/abc1234"))
                .andExpect(jsonPath("$.originalUrl").value("https://example.com"));
    }

    @Test
    void getApiUrls_returns200_withResponse() throws Exception {
        ShortenResponse response = new ShortenResponse("abc1234", "http://localhost:8080/abc1234", "https://example.com", null);
        given(urlService.resolve("abc1234")).willReturn(response);

        mockMvc.perform(get("/api/urls/abc1234"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("abc1234"));
    }

    @Test
    void getApiUrls_returns404_whenNotFound() throws Exception {
        given(urlService.resolve("missing")).willThrow(new UrlNotFoundException("Not found"));

        mockMvc.perform(get("/api/urls/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not found"));
    }

    @Test
    void getApiUrls_returns404_whenExpired() throws Exception {
        given(urlService.resolve("abc1234")).willThrow(new UrlExpiredException("URL expired"));

        mockMvc.perform(get("/api/urls/abc1234"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("URL expired"));
    }

    @Test
    void deleteApiUrls_returns204() throws Exception {
        willDoNothing().given(urlService).delete("abc1234");

        mockMvc.perform(delete("/api/urls/abc1234"))
                .andExpect(status().isNoContent());
    }

    @Test
    void getCode_redirects302_toOriginalUrl() throws Exception {
        ShortenResponse response = new ShortenResponse("abc1234", "http://localhost:8080/abc1234", "https://example.com", null);
        given(urlService.resolve("abc1234")).willReturn(response);

        mockMvc.perform(get("/abc1234"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com"));
    }
}
