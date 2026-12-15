# Changelog

All notable changes to the Paperless backend are documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [0.0.5-SNAPSHOT]

### Added
- GenAI dispatch/result feature package with RabbitMQ messaging and job attempt tracking.
- Flyway V7 `access_log_history` table for the schedule-service, which records one
  history row per XML access-log entry and deletes the processed file.

## [0.0.4-SNAPSHOT]

### Added
- S3-compatible document storage (`S3DocumentStorage` / RustFS) alongside `FileSystemDocumentStorage` behind `DocumentStoragePersistence`.
- Backend-owned OCR result handling (`OcrResultWorker` / `OcrResultService`) with Flyway V5 attempt tracking, expiring leases, bounded retries, and Elasticsearch indexing/cleanup.
- Elasticsearch full-text and fuzzy search (`ElasticsearchSearchPersistence`).
- Startup validation on `@ConfigurationProperties` (`ObjectStorageProperties`, `OcrMessagingProperties`, `OcrProcessingProperties`) and architecture tests enforcing controller/service boundaries.

### Changed
- Persistence updates use fetch-then-mutate inside JPA adapters, and document-type updates merge fields under the row lock.
- `OcrJobEntityMapper` migrated to MapStruct.
- Bearer-token validation moved into `AuthService`, and `AuthMapper` decodes Base64-encoded login passwords.
- Document version/lock conflicts map to HTTP `409 Conflict` via `DocumentConflictException`.
- Tracing exports to Elastic APM Server with predefined Kibana data views and dashboards (replacing `otel-collector`, Grafana, and Tempo).

## [0.0.3-SNAPSHOT]

### Dependencies
- Updated the Kotlin/Spring toolchain and direct libraries to current stable releases;
  see [dependency upgrade notes](../docs/dependency-upgrades.md) for versions and migration details.

### Added
- Index deletion on document deletion: after a document deletion commits, the backend
  publishes a `DocumentDeletion` message (field `documentId`; the AMQP message ID is the
  document ID) on the `paperless.ocr` exchange with routing key `document.deleted`
  (durable queue `paperless.ocr.deletions`, dead-lettered like the upload queue), and the
  OCR worker removes the document's Elasticsearch index entry. Like the post-commit
  storage-file deletion, a failed publish is logged and swallowed so a broker outage does
  not fail the delete. `RabbitOcrMessagePublisher` now shares one confirmed-publish path
  for upload and deletion messages.
- OpenTelemetry tracing via the OpenTelemetry Java agent
  (`opentelemetry-javaagent`, v2.33.1, downloaded into the runtime image and
  started with `-javaagent` through `JAVA_OPTS`): spans for HTTP requests,
  database access, and RabbitMQ publish are exported as OTLP to the
  OpenTelemetry collector (`OTEL_EXPORTER_OTLP_ENDPOINT`). The W3C
  `traceparent` context propagates with OCR messages into the worker. The log
  pattern now includes the current trace ID as `trace_id` (agent-injected
  Logback MDC).
- Project-local override of the openapi-generator `kotlin-spring` template
  (`openapi-templates/apiInterface.mustache`, wired via `templateDir` in `build.gradle.kts`) that
  appends a nullable `Authentication` parameter to every generated API method.
- `AuthenticatedPrincipalTest` covering the principal name parsing rules (happy path, uppercase
  canonical UUID, malformed, non-canonical, missing).

### Changed
- Principal resolution moved to the controller boundary: controllers extract the actor with
  `AuthenticatedPrincipal.userId(authentication)` from Spring MVC's injected `Authentication` and
  pass `actorId` explicitly into the service layer. `DocumentService`, `SearchService`, `TeamService`,
  and `UserService` signatures now declare `actorId` as their first parameter where authorization
  needs it, and no main-code class touches `SecurityContextHolder` anymore (a missing or
  unauthenticated `Authentication` yields 401 instead of 403). Unit tests pass the actor directly
  instead of stubbing the security context. The template is pinned to openapi-generator 7.11.0 and
  must be re-diffed against the upstream template on generator upgrades.
- Redundant service-level format validation removed (`UserServiceImpl.validateUsername`/`validatePassword`,
  `SearchServiceImpl` page/size checks, `DocumentServiceImpl` update-title check): the constraints
  live in `openapi.yaml` and are enforced by the generated DTOs/interfaces. New
  `pattern: '^\s*\S[\s\S]*$'` constraints on `CreateUserRequest.username`,
  `UpdateUserRequest.username`, and `UpdateDocumentRequest.title` close the whitespace-only gap the
  service checks used to cover.
- `GET /api/v1/documents/{id}` now returns `DocumentDetailResponse` (slim `DocumentResponse` fields
  plus `ocr_content` and `summary`). List, search, upload, and update responses return the slim
  `DocumentResponse`, so OCR text and summaries are no longer included in collection payloads.

### Removed
- `storage_key` from `DocumentResponse`: the MinIO object key is an internal implementation detail
  and was never consumed by the frontend.
- The built-in `OcrWorker` listener scaffold (`ocr/worker/OcrWorker.kt`) and the
  `OCR_WORKER_ENABLED` / `paperless.ocr.worker-enabled` property: real OCR processing happens in
  the separate `paperless-worker` application, so the disabled scaffold is no longer needed.

## [0.0.2-SNAPSHOT]

### Added
- MapStruct 1.6.3 (`mapstruct` + `kapt("org.mapstruct:mapstruct-processor")` in `build.gradle.kts`):
  all 12 mappers are now `@Mapper(componentModel = "spring")` interfaces and their
  implementations are generated at build time.
- `common/mapper/MappingConverters` — shared `@Named` converters (`toOffset`, `requireNotNull`)
  used by all mappers.
- 13 dedicated exception classes in `exception/` (one per `AppErrorMessage`, e.g. `UserNotFoundException`).
- Flyway V3 migration recreating `fk_team_members_team` with `ON DELETE CASCADE` so deleting a
  team removes its memberships at the database level.
- Layer-specific exceptions for the OCR queue pipeline: `OcrPublishException` (messaging layer,
  broker publish/confirm failure) and `OcrJobInvalidException` (service layer, outbox job without an
  id). `AppException` now accepts an optional cause.
- Boundary logging for the OCR dispatch loop: `OcrDispatchScheduler` logs transient publish failures
  at `WARN` and unexpected failures at `ERROR` with stack frames; `OcrDispatchServiceImpl` logs
  successful dispatches and `OcrWorker` logs message receipts at `INFO`.

### Changed
- Mappers are now Spring beans obtained via constructor injection: controllers and JPA
  persistence adapters inject the mapper interfaces instead of calling static mapper objects.
- Generated mapper implementations use constructor injection
  (`injectionStrategy = CONSTRUCTOR`), so unit tests can construct them without a Spring context.
- Pure field mappings (`toDto`, `toModel`, `toCredentials`, `toUpdateModel`) are generated with
  `unmappedTargetPolicy = ERROR`, so unmapped target properties fail the build.
- Throw sites and tests reference failure modes by exception type (`UserNotFoundException()`,
  `assertAppError(UserNotFoundException::class)`) instead of `AppErrorMessage` values.
- `TeamServiceImpl.deleteTeam` relies on the database cascade for membership removal instead of
  an explicit `deleteByTeamId` call.
- `RabbitOcrMessagePublisher` throws `OcrPublishException` instead of `IllegalStateException`, and
  `OcrDispatchServiceImpl` throws `OcrJobInvalidException` instead of relying on `requireNotNull`.

### Removed
- Hand-written field-copying mapper bodies, replaced by the generated implementations.
- Dead code with no call sites: `TeamMapper.applyUpdate`, `DocumentMapper.applyUpdate`.
- `deleteByTeamId` from `TeamMemberPersistence`, `JpaTeamMemberPersistence`, and
  `TeamMemberRepository` (no remaining call sites).
