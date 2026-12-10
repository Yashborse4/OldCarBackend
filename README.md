# OldCarBackend

Spring Boot 3.5 (Java 21) backend for a used-car marketplace supporting vehicle listings, search, dealer verification, real-time chat, media uploads, and analytics.

## Tech Stack

- **Runtime:** Java 21, Spring Boot 3.5.10, Gradle 8.10
- **API:** REST (`springdoc-openapi`), GraphQL (`spring-boot-starter-graphql`), STOMP WebSockets
- **Data:** PostgreSQL 16 (with Hibernate Spatial / JTS), Redis 7 (caching & rate limiting), OpenSearch 2.19 (search with DB fallback)
- **Storage & Auth:** Backblaze B2 (media storage), JWT (`jjwt`), Google OAuth, Firebase Admin

## Prerequisites

- Java 21 JDK
- PostgreSQL 16
- Redis 7 (optional in dev; falls back to DB-backed cache/rate-limiting when disabled)
- OpenSearch 2.x (optional; falls back to JPA specifications when `elasticsearch.enabled=false`)

## Quick Start

### Run Tests

```bash
./gradlew test --no-daemon
```

On Windows:

```powershell
.\gradlew.bat test --no-daemon
```

### Run Locally

1. Copy `.env.example` to `.env` and fill in required values (`DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, and Backblaze B2 credentials if testing uploads).
2. Start the application:

```bash
./gradlew bootRun
```

### Docker Compose

```bash
docker compose up -d --build
```

Nginx routes external HTTPS/WSS traffic to the Spring Boot container; PostgreSQL, Redis, and OpenSearch run on the internal Docker network.

## Environment Variables

See `.env.example` for the full template:

| Variable | Required | Description |
| --- | --- | --- |
| `DB_USERNAME`, `DB_PASSWORD` | Yes | PostgreSQL credentials |
| `JWT_SECRET` | Yes | 256-bit hex secret for signing JWTs |
| `JWT_ACCESS_EXPIRATION`, `JWT_REFRESH_EXPIRATION` | No | Token lifetimes in ms (defaults: `900000`, `604800000`) |
| `B2_APPLICATION_KEY_ID`, `B2_APPLICATION_KEY`, `B2_BUCKET_NAME`, `B2_BUCKET_ID`, `B2_CDN_DOMAIN` | For media | Backblaze B2 object storage credentials |
| `OPENSEARCH_PASSWORD` | For search | OpenSearch cluster password |
| `REDIS_PASSWORD` | No | Redis auth password |
| `EMAIL_HOST`, `EMAIL_PORT`, `EMAIL_USERNAME`, `EMAIL_PASSWORD`, `EMAIL_FROM` | No | SMTP settings for email notifications |
| `GOOGLE_CLIENT_ID` | No | Google Sign-In client ID |

## Project Structure

```text
src/main/java/com/carselling/oldcar/
├── annotation/     # Custom annotations (e.g. @RateLimit)
├── b2/             # Backblaze B2 client & file upload service
├── config/         # Spring, Security, Redis, OpenSearch, WebSocket, GraphQL, Swagger configs
├── controller/     # REST & GraphQL controllers (admin, auth, car, chat, file, user, moderation)
├── dto/            # Request/response DTOs and validation groups
├── exception/      # Domain exceptions & GlobalExceptionHandler
├── model/          # JPA entities
├── repository/     # Spring Data JPA repositories
├── security/       # JWT filters, UserPrincipal, SecurityConfig
├── service/        # Business logic (car, auth, chat, media, search, analytics, notifications)
├── specification/  # JPA Criteria specifications for DB search fallback
├── util/           # Shared utilities (PageableUtils, SecurityUtils, DateUtils)
└── websocket/      # STOMP WebSocket controllers, session manager, Redis pub/sub
```

## Engineering Notes

- **Pagination:** Always use `PageableUtils.createPageable(...)` across controllers and services; it enforces a `100` max page size.
- **Idempotency:** `IdempotencyService` uses Redis `setIfAbsent` when available and falls back to `DistributedFallbackCacheService.putIfAbsent(...)` (pessimistic DB lock) when Redis is unavailable.
- **Car Service Helpers:** `CarDtoMapper` handles pure entity-to-DTO conversions and `CarValidationHelper` handles request, status-transition, and media-limit validation.
- **Remaining Refactoring Targets:** `ChatService`, `B2FileService`, `AuthServiceImpl`, and `UserAnalyticsService` are still large single-class services and should be split by responsibility when next modified, accompanied by integration tests.
