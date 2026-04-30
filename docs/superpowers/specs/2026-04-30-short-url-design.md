# Short URL Service — Design Spec

**Date:** 2026-04-30  
**Stack:** Spring Boot 4, H2, JPA, Thymeleaf

---

## Overview

URL을 입력받아 7자리 랜덤 Base62 코드로 단축하고, 단축 URL 접근 시 원본 URL로 리다이렉트하는 서비스.  
REST API + Thymeleaf 웹 UI를 함께 제공한다.

---

## Architecture

```
[Browser / REST Client]
        │
        ▼
[UrlController]
  GET  /              → Thymeleaf UI
  POST /api/urls      → 생성
  GET  /api/urls/{code} → 조회
  DELETE /api/urls/{code} → 삭제
  GET  /{code}        → 302 리다이렉트
        │
        ▼
[UrlService]
  - generateCode()    : 7자리 Base62 랜덤, 중복 시 재시도 (최대 5회)
  - shorten()         : URL 저장
  - resolve()         : code → 원본 URL, 만료 검사
  - delete()          : code로 삭제
  - deleteExpired()   : 스케줄러 호출용
        │
        ▼
[UrlRepository] (Spring Data JPA)
        │
        ▼
[H2 Database] — 테이블: short_urls
```

---

## File Structure

```
src/main/java/com/example/shorturl/
  ├── ShortUrlApplication.java
  ├── controller/
  │   └── UrlController.java
  ├── service/
  │   └── UrlService.java
  ├── repository/
  │   └── UrlRepository.java
  ├── entity/
  │   └── ShortUrl.java          (JPA @Entity — 클래스)
  └── dto/
      ├── ShortenRequest.java    (record)
      └── ShortenResponse.java   (record)

src/main/resources/
  ├── templates/
  │   └── index.html             (Thymeleaf)
  └── application.yml
```

---

## Data Model

### Entity: `ShortUrl` (클래스)

| 필드 | 타입 | 제약 |
|------|------|------|
| id | Long | PK, auto-generated |
| code | String | unique, length=7, not null |
| originalUrl | String | length=2048, not null |
| createdAt | LocalDateTime | not null |
| expiresAt | LocalDateTime | nullable (null = 영구) |

### DTO (record)

```java
record ShortenRequest(String originalUrl, LocalDateTime expiresAt) {}
record ShortenResponse(String code, String shortUrl, String originalUrl, LocalDateTime expiresAt) {}
```

---

## API Endpoints

| Method | Path | Request | Response | 설명 |
|--------|------|---------|----------|------|
| GET | `/` | - | HTML | Thymeleaf UI |
| POST | `/api/urls` | `ShortenRequest` (JSON) | `ShortenResponse` (JSON) | Short URL 생성 |
| GET | `/api/urls/{code}` | - | `ShortenResponse` (JSON) | URL 정보 조회 |
| DELETE | `/api/urls/{code}` | - | 204 No Content | Short URL 삭제 |
| GET | `/{code}` | - | 302 Redirect | 원본 URL로 리다이렉트 |

---

## Base URL 설정

`application.yml`에 `app.base-url` 프로퍼티로 설정:

```yaml
app:
  base-url: http://localhost:8080
```

`ShortenResponse.shortUrl` = `{base-url}/{code}` 형태로 반환.

---

## URL Code Generation

- 문자셋: `[A-Z][a-z][0-9]` (62자) → 7자리 = 약 3.5조 가지
- `SecureRandom`으로 랜덤 생성
- DB 중복 확인 후 충돌 시 재시도, 최대 5회 → 초과 시 500 에러

---

## Expiration

- `expiresAt`이 null이면 영구 유효
- 접근 시 `expiresAt < now()` 체크 → 만료면 404 반환
- 스케줄러: `@Scheduled(cron = "0 0 0 * * *")` — 매일 자정 만료 URL 일괄 삭제

---

## Error Handling

| 상황 | HTTP | Body |
|------|------|------|
| 존재하지 않는 code | 404 | `{"error": "Not found"}` |
| 만료된 URL | 404 | `{"error": "URL expired"}` |
| 잘못된 URL 형식 | 400 | `{"error": "Invalid URL"}` |
| code 생성 재시도 초과 | 500 | `{"error": "Failed to generate unique code"}` |

---

## UI (Thymeleaf — 단일 페이지)

- URL 입력 폼 + 만료일시 선택 (optional datetime-local input)
- 생성 결과: Short URL 표시 + 복사 버튼
- 삭제: code 입력 후 삭제 버튼
- 에러 메시지 인라인 표시

---

## Scheduler

```java
@Scheduled(cron = "0 0 0 * * *")
public void deleteExpiredUrls() { ... }
```

`@EnableScheduling`을 `ShortUrlApplication`에 추가.
