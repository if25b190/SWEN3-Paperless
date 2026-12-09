# Changelog

All notable changes to the Paperless OCR worker are documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [0.0.5-SNAPSHOT]

### Changed
- OCR worker exceptions migrated to the shared `AppException` pattern with ERROR-level failure logging.

## [0.0.4-SNAPSHOT]

### Added
- Startup validation on `@ConfigurationProperties` and architecture tests enforcing controller/service boundaries.

### Changed
- Exception hierarchy migrated to the shared `AppException` pattern (`sealed class AppException` + `AppErrorMessage`) like the backend and genai worker: `OcrEngineException`, `OcrSourceMissingException` (replacing `FileNotFoundException`), `DocumentFilePersistenceException`, and `OcrPublishException` (renamed from `OcrResultPublishException`) are now `AppException` subtypes in `ocr/exception/`.
- Workers publish OCR results with job/attempt IDs through RabbitMQ (`OcrRequest` requires `attemptId`); the backend owns document updates, Elasticsearch indexing, and deletion cleanup.
- OCR source lookup and temporary-file cleanup moved behind `DocumentFilePersistence` (`LocalFirstDocumentFilePersistence`, `S3DocumentFilePersistence`).
- Tracing exports to Elastic APM Server instead of `otel-collector`, Grafana, and Tempo.

### Fixed
- Mapped the OpenAPI Generator Gradle plugin module in `settings.gradle.kts` for CI builds.

### Removed
- Worker JPA entities, PostgreSQL/H2 drivers, transactions, and Elasticsearch client so OCR no longer holds a database connection or row lock.

## [0.0.3-SNAPSHOT]

### Added
- Elasticsearch index cleanup for deleted documents. The worker now also consumes
  `DocumentDeletion` messages from the `paperless.ocr.deletions` queue (exchange
  `paperless.ocr`, routing key `document.deleted`) that the backend publishes after a
  document deletion commits, and removes the document's entry from the index via the new
  `DocumentIndexPersistence.delete` method (`ElasticsearchDocumentIndexPersistence`
  uses the client's `DeleteRequest`, which is idempotent for missing entries).
  If a document is deleted while OCR is running, `process` re-checks the document
  before the final status update and removes the freshly created index entry instead
  of completing the document, so an index entry can never outlive its document.

### Fixed
- OCR now downloads the source document from S3/RustFS by its full storage key when
  it is not present in the shared `document-files` volume, so uploads stored via the
  backend's S3 storage no longer fail with "Source file not found". The legacy flat
  volume layout is still preferred when the file exists locally; downloaded files are
  written to a temporary file and deleted after processing.

### Dependencies
- Updated the Kotlin/Spring toolchain and direct libraries to current stable releases;
  see [dependency upgrade notes](../docs/dependency-upgrades.md) for versions and migration details.

### Changed
- Merged upstream observability with the RustFS backend and local Logstash fixes.
  Grafana uses separate indexed log datasources, trace links, a selected-trace
  panel, and a valid table sort configuration. The collector uses OTLP gRPC and
  Compose pins the container endpoint independently of native `.env.local` values.
  `infra/observability/verify.py` checks live parsing, provisioning, and trace lookup.
- Listener startup now follows Spring's container configuration, including
  `paperless.worker.enabled` / `WORKER_ENABLED`, so disabled tests do not contact a broker.
  AUTO acknowledgment happens after the processing transaction finishes; prefetch is one
  document per consumer. JSON conversion uses the listener DTO's inferred type and trusts
  only the worker DTO package.
- The processing service now owns its transaction and status guards, matching the backend.
  The JPA adapter only locks, maps, checks versions, updates, and flushes domain values.
  Each attempt holds the document lock through extraction and indexing, preventing duplicate
  processing and rolling back an interrupted attempt's claim. This also holds a database
  connection during OCR; size worker concurrency and the connection pool accordingly.
- A handled processing failure commits `FAILED` using a domain `AppException` with an explicit
  rollback exception, then propagates to the listener. Database failures still roll back.
  The default three retries mean four total attempts before dead lettering.
- Spotless/ktlint now enforce worker formatting in the Gradle check and CI. Architecture tests
  check the persistence boundary and prohibit service-to-service dependencies.
- Broker integration tests cover backend type headers, plain JSON, duplicate delivery,
  recovery on retry, exhausted retries, and malformed messages using isolated queues and H2.
  CI runs these against RabbitMQ. Locally, set `PAPERLESS_RABBITMQ_TEST=true` and provide
  `RABBITMQ_HOST`, `RABBITMQ_USER`, and `RABBITMQ_PASS` before running `./gradlew test`.

### Added
- OpenTelemetry tracing via the OpenTelemetry Java agent
  (`opentelemetry-javaagent`, v2.33.1, downloaded into the runtime image and
  started with `-javaagent` through `JAVA_OPTS`): spans for RabbitMQ consume and
  database access are exported as OTLP to the OpenTelemetry collector
  (`OTEL_EXPORTER_OTLP_ENDPOINT`). OCR jobs join the publisher/dispatch trace
  using W3C AMQP headers. The database outbox does not retain the original upload
  HTTP trace context. Console logs expose `trace_id`; ECS JSON exposes `trace.id`.
- New standalone Spring Boot (Kotlin) application `paperless-worker` that runs the OCR worker
  service. It consumes `OcrRequest` messages from the RabbitMQ queue `paperless.ocr.requests`
  (exchange `paperless.ocr`, routing key `document.uploaded`) that the backend's dispatch
  scheduler publishes after a document upload.
- Anti-corruption layer for the `documents` table, mirroring the backend's layered architecture:
  the service only sees the narrow `WorkerDocument` domain model; `OcrDocumentPersistence` is the
  domain-facing interface and `JpaOcrDocumentPersistence` the `@Repository` adapter that keeps
  `WorkerDocumentEntity`, the Spring Data repository, and the pessimistic row lock behind the
  boundary. Entity ↔ model mapping is generated by MapStruct
  (`WorkerDocumentEntityMapper` in the same shape as the backend's `TeamEntityMapper`:
  `toModel` / `toEntity` / `applyTo`, `componentModel = "spring"`, constructor injection,
  `unmappedTargetPolicy = ERROR`).
- `OcrWorker` Rabbit listener (`ocr/worker/`) with container startup bound to `paperless.worker.enabled`
  so the queue is only consumed when the worker is explicitly enabled. The listener binds the
  wire format `OcrRequestDTO` (`ocr/dto/`) and maps it to the `OcrRequest` model through
  `OcrRequestMapper` (`ocr/mapper/`) in the same style as the backend's `TeamMapper`
  (MapStruct, `componentModel = "spring"`, constructor injection, `unmappedTargetPolicy = ERROR`),
  so the service layer never sees broker DTOs. The worker's message converter uses
  `TypePrecedence.INFERRED`, so the listener's parameter type wins over the `__TypeId__` header
  the backend's publisher stamps onto each message.
- `OcrRequestDTO` is generated from `src/main/resources/openapi.yaml` - the broker message
  contract for the `paperless.ocr` queue - with the `org.openapi.generator` Gradle plugin
  (`kotlin-spring`, models only), mirroring the backend's `openApiGenerate` task: the generated
  sources are added to the main source set, and `compileKotlin` / `kaptGenerateStubsKotlin`
  depend on `openApiGenerate`. The model-only restriction skips the generator's API support files
  (`ApiUtil`, `Exceptions`, `SpringDocConfiguration`), which would not compile without a web
  stack. `swagger-annotations-jakarta` is added for the generated `@Schema` annotations.
- `OcrProcessingService` / `OcrProcessingServiceImpl` (`ocr/service/`) implementing the
  locked lookup → claim → extract → index → complete/fail flow. Only pending or failed
  documents are processed; completed and already in-progress documents are skipped.
  Status changes use immutable domain model copies, and services never receive JPA entities.
- `TesseractOcrEngine` (`ocr/engine/`) implementing the `OcrEngine` port. It rasterizes each PDF
  page to PNG with **Ghostscript** (`gs -sDEVICE=png16m -r<DPI>`) and then runs **Tesseract**
  (`tesseract <png> <out> -l <languages>`) on each page, concatenating the per-page text. Both
  binaries are resolved from `PATH` and invoked with a configurable per-process timeout.
- `WorkerDocumentEntity` / `OcrDocumentPersistence` / `JpaOcrDocumentPersistence` /
  `OcrDocumentRepository` (`ocr/entity/`, `ocr/persistence/`) giving the worker its own narrow
  view of the `documents` table so it can claim, complete, and fail documents without depending on
  the backend's feature code.
- Configuration via `paperless.worker.*` (`ocr/config/OcrWorkerProperties.kt`): `enabled`,
  `storage-dir` (default `/tmp/paperless-documents`), `tesseract-languages` (default `eng`), `dpi`
  (default `300`), `process-timeout` (default `120s`), `final-status` (default `COMPLETED`), and
  `index-name` (default `paperless-documents`).
- Elasticsearch indexing of OCR results for full-text search. After successful text extraction the
  extracted text is indexed **before** the document is marked complete, so a `COMPLETED` document
  always has a search entry. Cross-store access follows the repository's layered architecture:
  `OcrProcessingServiceImpl` depends on the domain-facing `DocumentIndexPersistence` port, and the
  `ElasticsearchDocumentIndexPersistence` adapter (`ocr/persistence/`) uses the auto-configured
  `ElasticsearchClient` (`spring-boot-starter-elasticsearch`; connection from
  `ELASTICSEARCH_HOST`, `ELASTICSEARCH_PORT`, `ELASTIC_USER`, `ELASTIC_PASSWORD` via
  `spring.elasticsearch.*`). The index `paperless-documents` (configurable via `OCR_INDEX_NAME`)
  stores one document per `documentId` - `IndexedDocument` (`ocr/model/`) with `id` (keyword),
  `content` (text), and `indexedAt` (date) - and is created at startup if missing
  (`ensureIndex`, whose failure is tolerated so a temporarily unavailable cluster does not block
  worker boot). A failed index run marks the document `FAILED` and the message retry reprocesses
  and reindexes it; indexing by `documentId` is idempotent. The compose stack adds a single-node
  `elasticsearch` service (security disabled, data in the `elasticsearch-data` volume) that the
  worker depends on.
- Structured file logging through Spring Boot's ECS formatter, enabled by
  `WORKER_LOG_FILE`. Compose writes `/var/log/paperless-worker/worker.json` on the
  `worker-logs` volume. Rotation is bounded at 10 MB per file, seven days, and
  100 MB total archives. Logstash sends events to `paperless-worker-logs-*` using
  a stable original-line hash to deduplicate replay. The Java agent's `trace_id`
  and `span_id` are normalized to ECS `trace.id` and `span.id` for Grafana links.
- RabbitMQ listener configuration (`ocr/config/OcrWorkerRabbitConfiguration.kt`) with retry
  (3 retries, exponential backoff) and `default-requeue-rejected: false` so failed messages reach
  the dead-letter queue rather than looping.
- `Dockerfile` (multi-stage) installing `tesseract-ocr`, `tesseract-ocr-eng`, and `ghostscript`
  into the runtime image, running as a non-root `spring` user.
- Test suite: `TesseractOcrEngineTest`, `JpaOcrDocumentPersistenceTest`,
  `OcrProcessingServiceImplTest`, `OcrPipelineIntegrationTest`, `WorkerApplicationTests`,
  `ElasticsearchDocumentIndexPersistenceTest` (mocked `ElasticsearchClient`), and the gated
  `ElasticsearchIndexingIntegrationTest`, which runs against a live Elasticsearch when one is
  reachable at `ELASTICSEARCH_HOST`/`ELASTICSEARCH_PORT` and is skipped otherwise.

### Notes
- The worker shares the `document-files` volume with the backend at
  `/tmp/paperless-documents` and reads uploaded files by `storageKey`.
- The backend's built-in `OcrWorker` scaffold (and its `OCR_WORKER_ENABLED` property) was removed
  from `paperless-backend`; this application is the only consumer of `paperless.ocr.requests`.
