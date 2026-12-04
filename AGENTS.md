# AGENTS.md

Backend for **GameLibrary** (video game library). Java 25, Spring Boot 4, Maven, hexagonal architecture. Game data comes from IGDB in real time; users and their libraries live in a local H2 database.

Frontend lives in a separate repo (Angular 22). This repo owns the API contract: `src/main/resources/api/openapi.yaml`.

## Commands

| Task | Command |
|:--|:--|
| Full build + tests + JaCoCo | `mvn clean verify` |
| Run locally | `set -a && source .env && set +a && mvn spring-boot:run` |
| Run with Docker | `docker compose up --build` |

Required env vars (no defaults, the app and the tests do not start without them): `IGDB_CLIENT_ID`, `IGDB_CLIENT_SECRET`, `JWT_SECRET`. Optional: `CORS_ALLOWED_ORIGINS`.
`JWT_SECRET` must be a single-line base64 string decoding to at least 32 bytes: `openssl rand -base64 64 | tr -d '\n'`. Never commit `.env` or real secrets.

## Architecture

```
com.proyecto
├── domain                  Models (records) and domain exceptions
├── application
│   ├── port.in             Use-case interfaces: *ServiceInterface
│   ├── port.out            Output ports: *RepositoryInterface, *ProviderInterface
│   └── service             Use-case implementations
└── infrastructure
    ├── adapter.in.web      Controllers, MapStruct mappers, GlobalExceptionHandler
    ├── adapter.out.persistence   JPA entities, Spring Data repositories, Jpa*Adapter
    ├── provider            IgdbApiAdapter
    ├── security            JwtAuthenticationFilter, JwtTokenProvider
    └── config              Security, CORS, cache, rate limiter, IGDB client
```

Dependency direction: `infrastructure → application → domain`.

- New use case: interface in `port.in`, implementation in `application.service`, controller in `adapter.in.web`.
- New external dependency (DB, HTTP API): define a port in `port.out`, implement it in `infrastructure`. Services never import JPA entities or `RestTemplate`.
- JPA entities (`*Entity`) never leave `adapter.out.persistence`. Adapters convert to/from domain records.

## API contract (contract-first)

- Controllers implement interfaces generated from `openapi.yaml` (`com.proyecto.videogames.generated.api`, DTOs in `...generated.model`). Output goes to `target/generated-sources/openapi`.
- **Never edit generated code.** To change an endpoint or DTO: edit `openapi.yaml` first, then `mvn clean verify`, then adapt controller and mapper.
- `/health` is a manual `HealthController`, not generated.
- Keep the Spring Security matchers in `SecurityConfig` in sync with the paths and the `security: []` overrides in the spec.
- Breaking changes to the spec break the frontend repo. Say so in the commit body.

## Conventions

- Domain models are `record`s. Mappers are MapStruct with `componentModel = "spring"`.
- Constructor injection, no field `@Autowired`.
- Controllers contain no business logic: map, delegate, wrap in `ResponseEntity`.
- "Not found" is a subclass of `NotFoundException` (mapped to 404 in `GlobalExceptionHandler`). Add new mappings there, not in controllers.
- Library endpoints must call `checkAuthorization(userId)` in `LibraryService`. A user can only access their own library (403 otherwise). Any new endpoint under `/users/{userId}/...` needs the same check and a test for it.
- Naming: tests are `*UnitTest` (Mockito, `MockRestServiceServer`) and `*IntegrationTest` (`@SpringBootTest` + `MockMvc`, in-memory H2).
- Tests use Jackson 3 (`tools.jackson.databind.ObjectMapper`). Domain records still use `com.fasterxml.jackson.annotation`.
- Comments and Javadoc are Spanish in existing code; identifiers are English. Follow the file you are editing.

## Workflow for agents

1. Read the relevant port interface and the existing adapter before adding code.
2. If the change touches the API, edit `openapi.yaml` first.
3. After every change run `mvn clean verify`. Do not report a task as done unless it passes. If env vars are missing, say so instead of skipping tests.
4. Add or update tests with the change: unit test for the service or adapter, integration test if a route changes.
5. Keep diffs small, one logical change per commit.

## Runtime behaviour to remember

- IGDB responses are cached in memory (`ConcurrentMapCacheManager`) and **never expire** until restart.
- IGDB failures are logged and returned as empty results, not as errors. `existsByExternalId` returns `false` on failure, which surfaces as 404 in the library endpoints.
- The rate limiter is a single global `Bucket` (10 req/s), not per client.
- `IgdbApiAdapter` keeps the access token in plain fields without synchronization.
- `SecurityConfig` is `@Profile("!test")`.

## Known debt

- `/h2-console/**` is `permitAll()` and enabled in `application.yml`. Dev only; move it behind a `dev` profile before any public deployment.
- Domain records carry Jackson annotations (`Game`, `Artwork`, `PlatformType`).
- `UserService` depends directly on `JwtTokenProvider` and Spring Security's `AuthenticationManager`.
- Dockerfile runs as root and has no `HEALTHCHECK`.

## Commits

Conventional Commits, in English: `feat:`, `fix:`, `refactor:`, `test:`, `docs:`, `chore:`, `ci:`. Short imperative subject (max 72 chars), blank line, body as a bullet list explaining what and why.

```
fix: return 404 when game does not exist in IGDB

- Add existsByExternalId check before saving to the library
- Cover the new path in LibraryServiceUnitTest
```