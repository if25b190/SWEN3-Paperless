# SWEN3 - Paperless

*Philip Duong & Patrick Hornek*

A document management and processing platform with a Spring Boot (Kotlin) backend, an OCR worker (Ghostscript + Tesseract), a GenAI summarization worker (Mistral AI), an access-log batch service, and a Next.js (TypeScript) frontend, backed by PostgreSQL, RabbitMQ, RustFS (S3), and the Elastic Stack.

## Getting Started

### Prerequisites

- **[Docker](https://docs.docker.com/get-docker/)** & **[Docker Compose](https://docs.docker.com/compose/)** (v2.24+)

*(Optional for native runs: Java 25 LTS, Gradle 9.9.1, Node.js 26.13.1+, pnpm 12.21.0)*

### 1. Configure Environment

```bash
cp .env.example .env.local
```

Adjust credentials, ports, or API keys (such as `OPENAI_API_KEY` for Mistral AI summaries) in `.env.local`. See [`.env.example`](.env.example) for all available options.

### 2. Run the Stack

```bash
docker compose --env-file .env.local up --build -d
```

*(Shortcut: `./start_compose.sh`)*

Useful commands:

```bash
docker compose --env-file .env.local ps        # container status
docker compose --env-file .env.local logs -f   # follow logs
docker compose --env-file .env.local down      # stop containers
docker compose --env-file .env.local down -v   # stop and delete volumes
```

## Endpoints

| Service | URL | Notes |
| :--- | :--- | :--- |
| **Frontend UI** | [http://localhost:3000](http://localhost:3000) | Next.js web app |
| **Backend API** | [http://localhost:8080/api/v1](http://localhost:8080/api/v1) | Spring Boot REST API |
| **Swagger UI** | [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) | Interactive OpenAPI docs |
| **OpenAPI Spec** | [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs) | Raw OpenAPI v3 JSON |
| **PostgreSQL** | `localhost:5432` | Credentials in `.env.local` |
| **RabbitMQ UI** | [http://localhost:15672](http://localhost:15672) | Credentials in `.env.local` |
| **RustFS Console** | [http://localhost:9001](http://localhost:9001) | S3 object storage (credentials in `.env.local`) |
| **Kibana** | [http://localhost:5601](http://localhost:5601) | Search index, logs dashboard & APM traces |

## Architecture

- **`paperless-backend`** (`backend`): Spring Boot REST API (`/api/v1`), bearer-token auth & team access control, PostgreSQL, RustFS (S3) storage, transactional outbox, and Elasticsearch full-text search.
- **`paperless-ui`** (`ui`): Next.js web interface.
- **`rustfs`** + **`rustfs-init`**: Private S3-compatible bucket (`S3_BUCKET`) for uploaded documents.

### OCR & GenAI Messaging

- **Outbox & leases**: Uploads save the document and an OCR outbox job in one DB transaction; a background dispatcher publishes to RabbitMQ (`paperless.ocr` → `paperless.ocr.requests`) with publisher confirms and an expiring per-attempt lease (`OCR_LEASE_DURATION`, `OCR_MAX_ATTEMPTS`).
- **OCR (`ocr-worker`)**: Reads files from RustFS, extracts text via Ghostscript + Tesseract (no DB or Elasticsearch access), and publishes `STARTED`/`SUCCEEDED`/`FAILED` results to `paperless.ocr.results`.
- **GenAI (`genai-worker`)**: On accepted OCR success, the backend indexes text in Elasticsearch and dispatches a `genai_jobs` outbox message (`paperless.genai` → `paperless.genai.requests`). `genai-worker` summarizes via Mistral AI and replies on `paperless.genai.results`, advancing status to `COMPLETED`.
- **Deletions**: Document deletion publishes `document.deleted` (`paperless.ocr.deletions`) so a backend listener removes the Elasticsearch entry.

### Elasticsearch & Kibana Pipelines

- **Search (`paperless-documents`)**: Full-text OCR search with optional fuzzy matching and highlight snippets; allowed document IDs are resolved from ownership/team membership before querying Elasticsearch.
- **Worker logs (`paperless-worker-logs-*`)**: `ocr-worker` and `genai-worker` write JSON lines to shared volumes, tailed by `logstash` (`infra/logstash/`).
- **Container logs (`paperless-container-logs`)**: `elastic-agent` tails Docker container logs and runs the ingest pipeline (`infra/elasticsearch/pipelines/`) to parse Spring Boot lines into ECS fields (`log.level`, `log.logger`, `http.request.id`, `trace.id`).
- **Traces (`traces-apm.*`) & dashboards**: Services export OTLP traces to `apm-server` (propagating W3C `traceparent` over AMQP). One-shot `elasticsearch-bootstrap` and `kibana-bootstrap` (`infra/kibana/`) provision index templates, data views, and the **[Paperless] Logs** dashboard.

### XML Access-Log Batch (`schedule-service`)

- A Spring Batch job (`accessLogJob`) runs on `SCHEDULE_CRON` (default every 5 min) using an in-memory `ResourcelessJobRepository` (no `BATCH_*` tables).
- Scans `ACCESS_LOG_DIR` for `SCHEDULE_FILENAME_PATTERNS` (`access-*.xml`), parses `<entry>` nodes (`timestamp`, `username`, `action`; optional `resource`, `ip-address`) with a DTD/XXE-hardened DOM parser, writes chunks (`SCHEDULE_CHUNK_SIZE`, default `10`) to `access_log_history` (Flyway `V7`), and deletes files only after chunk commit. Unparsable files remain in place and log a `WARN`.

## Testing

The standard backend test suite runs without external services (`./gradlew test` in `paperless-backend`).

Optional live integration checks (from `paperless-backend`, against running RustFS / RabbitMQ):

```bash
PAPERLESS_S3_TEST=true ./gradlew test --tests '*S3DocumentStorageIntegrationTest'
PAPERLESS_RABBITMQ_TEST=true ./gradlew test --tests '*RabbitOcrMessagePublisherIntegrationTest'
```

## Documentation

- [Team & document access](docs/team-document-access.md)
- [API versioning](docs/api-versioning.md)
- [Logging & tracing](docs/logging.md)
- [Environment configuration](.env.example)
