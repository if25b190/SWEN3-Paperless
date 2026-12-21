# SWEN3 - Paperless

### Philip Duong & Patrick Hornek

A document management and processing platform consisting of a Spring Boot (Kotlin) backend, an OCR worker (Ghostscript + Tesseract), a GenAI summarization worker (Mistral AI), and a Next.js (TypeScript) web interface, backed by PostgreSQL and RabbitMQ.

---

## Getting Started Locally

### Prerequisites

- **[Docker](https://docs.docker.com/get-docker/)** & **[Docker Compose](https://docs.docker.com/compose/)** (v2.24+)

*(Optional for running services natively without Docker: Java 25 LTS, Gradle 9.9.1, Node.js 26.13.1+, and pnpm 12.21.0)*

---

### 1. Configure Environment Variables

Create your local environment configuration file from the template:

```bash
cp .env.example .env.local
```

Adjust any values (such as credentials, ports, or passwords) in `.env.local` as needed. All services in Docker Compose read from this file.

---

### 2. Start the Stack with Docker Compose

Build and launch all containers in detached mode:

```bash
docker compose --env-file .env.local up --build -d
```

This starts:
- **`backend`**: Spring Boot REST API
- **`ocr-worker`**: OCR worker - consumes OCR jobs from RabbitMQ and extracts text with Ghostscript + Tesseract
- **`genai-worker`**: GenAI worker - consumes OCR-completed jobs from RabbitMQ and generates document summaries via Mistral AI
- **`schedule-service`**: Access-log processor - periodically parses XML access logs from a drop folder into the `access_log_history` table and removes processed files
- **`ui`**: Next.js frontend application
- **`db`**: PostgreSQL 18 database
- **`rabbitmq`**: RabbitMQ broker with the management UI
- **`rustfs`**: Persistent S3-compatible document storage; `rustfs-init` creates the private bucket
- **`elasticsearch`**: Elasticsearch - the OCR document search index and the log store
- **`kibana`**: Kibana UI for browsing the search index and the logs
- **`elastic-agent`**: [Elastic Agent](https://www.elastic.co/what-is/elastic-agent) - tails every service's container logs and ships them to Elasticsearch
- **`apm-server`**: [Elastic APM Server](https://www.elastic.co/guide/en/apm) - receives the OTLP traces exported by the backend and worker and indexes them into Elasticsearch

---

### 3. Service Endpoints

Once all services are healthy and running:

| Service | URL | Description |
| :--- | :--- | :--- |
| **Frontend UI** | [http://localhost:3000](http://localhost:3000) | Next.js user interface |
| **Backend REST API** | [http://localhost:8080/api/v1](http://localhost:8080/api/v1) | Spring Boot backend |
| **Swagger UI** | [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) | Interactive OpenAPI documentation |
| **OpenAPI v3 Spec** | [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs) | Raw OpenAPI JSON definition |
| **PostgreSQL** | `localhost:5432` | Relational database (user/pass in `.env.local`) |
| **RabbitMQ Management** | [http://localhost:15672](http://localhost:15672) | Queues and connections (credentials in `.env.local`) |
| **RustFS Console** | [http://localhost:9001](http://localhost:9001) | Object storage (credentials in `.env.local`) |
| **Kibana** | [http://localhost:5601](http://localhost:5601) | Search index, logs, and traces UI |

---

### Authentication

Public registration (`POST /api/v1/users`) does not grant access to other users' documents. Documents are private to their uploader unless assigned to a team, where access follows current membership. See [Team and document access](docs/team-document-access.md) for roles, sharing, and existing-database compatibility. Login returns an opaque bearer token and replaces the account's previous session. Existing development accounts with plaintext passwords must be recreated before they can log in.

### Application Logging

Application logs default to `INFO`; set `PAPERLESS_LOG_LEVEL=DEBUG` in `.env.local`
for request timing and search diagnostics. Each request returns an `X-Request-ID`
that also appears in its application logs. The applications additionally export
distributed traces (OpenTelemetry): logs inside an active span carry a `trace_id` that
selects the corresponding trace in [Kibana](#4--viewing-logs--status). See [Logging](docs/logging.md) for the recorded events and privacy
rules.

### OCR Messaging

Each upload saves a pending OCR job alongside the document in one database
transaction. A background dispatcher publishes it to RabbitMQ and removes the
pending job only after the broker confirms delivery to a queue. If RabbitMQ is
unavailable, uploads still succeed and pending jobs retry every second by default.
Rolled-back uploads never publish OCR requests. Uploaded files are stored in the
private RustFS bucket configured by `S3_BUCKET`, persisted in `rustfs-data`.
Upload, download, and deletion use the same `documents/...` object key sent to
the OCR queue. Authorization still runs in the backend before accessing storage.

The backend defaults to S3 storage. Native runs use `S3_ENDPOINT` (default
`http://localhost:9000`); Compose uses `http://rustfs:9000`. Set `RUSTFS_ACCESS_KEY`,
`RUSTFS_SECRET_KEY`, `S3_BUCKET`, and `S3_REGION` in `.env.local`. The bucket is
created before the backend starts and is never made public. Rollbacks remove
newly uploaded objects; document deletion removes the object after database commit.

For an existing installation, stop uploads, set `MIGRATE_LEGACY_DOCUMENTS=true`
for one Compose startup, and reset it after `rustfs-init` completes. This copies
the old `document-files` volume into the bucket under the existing object keys.
The original volume remains intact. Restarting the stack normally does not copy
legacy files. Tests use `DOCUMENT_STORAGE_TYPE=local` and require no storage server.

To verify the S3 adapter against a running RustFS instance, run from `paperless-backend`:

```bash
PAPERLESS_S3_TEST=true ./gradlew test --tests '*S3DocumentStorageIntegrationTest'
```

The durable exchange `paperless.ocr` routes `document.uploaded` to
`paperless.ocr.requests`. Requests contain `jobId`, `documentId`, `storageKey`,
`contentType`, and `attemptId`; the AMQP message ID remains the stable `jobId`.
The backend retains the job until a terminal result is accepted. Each dispatch
gets a new attempt token and an expiring lease, so a worker crash or a lost result
can be recovered without retaining a document lock during OCR.

The **`ocr-worker`** application (`ocr-worker`) only reads source files and
runs **Ghostscript** and **Tesseract**. It uses S3, with the shared document volume
as a legacy fallback, and publishes `STARTED`, `SUCCEEDED`, or `FAILED` JSON results
to `document.ocr.result` / `paperless.ocr.results`. Results carry the job, document,
and attempt IDs, and successful results include `ocrContent`. The worker has no
JPA mapping, database driver, or Elasticsearch client.

The backend consumes results in short transactions. It locks the document, checks
the active attempt, and updates only processing fields, preserving metadata edits.
Accepted successes are indexed by document ID in Elasticsearch before the status
advances to `GENAI_IN_PROGRESS` (or `COMPLETED` via `OCR_FINAL_STATUS`). When
`OCR_FINAL_STATUS` is `GENAI_IN_PROGRESS`, the backend also enqueues a `genai_jobs`
outbox row and dispatches `GenaiRequest` (`jobId`, `documentId`, `extractedText`,
`attemptId`) to `paperless.genai` / `paperless.genai.requests` (`document.ocr.completed`).
The **`genai-worker`** application (`genai-worker`) summarizes `extractedText` using
Mistral AI and publishes `GenaiResult` (`STARTED`, `SUCCEEDED`, `FAILED`) to
`document.genai.result` / `paperless.genai.results`. Accepted GenAI successes store
`summary` and advance the document status to `COMPLETED`. Duplicate
terminal results and obsolete attempts are ignored. Results for deleted documents
are ignored before indexing, so late workers cannot recreate their search entries.
The index (`OCR_INDEX_NAME`, default `paperless-documents`) contains `id`, `content`,
and `indexedAt` and is provisioned on the first accepted success.

Full-text search queries the same Elasticsearch index for OCR content, with optional
fuzzy matching, relevance scores, and HTML-escaped highlight snippets. Current
private ownership and team memberships determine the allowed document IDs before
Elasticsearch ranks, counts, or paginates hits. Results use current document metadata
from the database. Documents become searchable after OCR indexing and Elasticsearch
refresh; a missing index returns an empty page. Titles and summaries are returned
as metadata but are not indexed for full-text matching.

`OCR_LEASE_DURATION` defaults to 10 minutes, measured from dispatch; configure it
above the maximum queue wait plus total document processing and result delivery
time. `OCR_PROCESS_TIMEOUT` limits each tool invocation, not the whole document.
Failed attempts retry after `OCR_RETRY_DELAY` (5 seconds), with a fresh token.
`OCR_MAX_ATTEMPTS` (4) bounds failures and expired leases; exhaustion leaves the
document `FAILED`. Duplicate broker deliveries can repeat OCR computation, but
accepted results are idempotent. Publisher confirms and mandatory returns protect
both message directions. Conversion errors and exhausted broker delivery retries
are routed to `paperless.ocr.failed`; OCR engine failures are reported to the
backend, which owns processing retries. Database updates and Elasticsearch are
separate systems: indexing failures roll back result application, allowing replay.

The same exchange routes `document.deleted` to `paperless.ocr.deletions`. After
deletion commits, the backend publishes the document ID; a backend listener removes
its search entry. The existing deletion publication remains best effort: a broker
outage at deletion can leave an old index entry, although late OCR cannot create
one. PostgreSQL cascades deletion to its retained OCR job.

Upgrade the backend and worker together, stopping old workers before the backend
runs Flyway V5. V5 retains existing queued jobs and creates recovery jobs for
`PENDING` / `OCR_IN_PROGRESS` documents whose old outbox rows were already removed.
Old request messages without an attempt token go to the dead-letter queue; the
new or retained jobs dispatch compatible requests. Do not replay old message
bodies unchanged. Configure Elasticsearch on the backend using
`ELASTICSEARCH_HOST`, `ELASTICSEARCH_PORT`, `ELASTIC_USER`, and `ELASTIC_PASSWORD`.

The same Elasticsearch instance also stores worker log events. Both `ocr-worker`
and `genai-worker` append each log event as a JSON line to the files configured by
`OCR_WORKER_LOG_FILE` and `GENAI_WORKER_LOG_FILE` (optional for native runs); in the
compose stack those files live on the shared `ocr-worker-logs` and `genai-worker-logs`
volumes, which the `logstash` service tails and writes to the `paperless-worker-logs-*`
index (pipeline in `infra/logstash/`). The `kibana` service (bound to
`127.0.0.1:${KIBANA_PORT:-5601}`) provides the UI for both indices.

The **`elastic-agent`** service (a standalone
[Elastic Agent](https://www.elastic.co/what-is/elastic-agent)) collects a second
class of logs: it tails the container logs of every service in the stack from the
Docker log directory and ships them to Elasticsearch as the
`paperless-container-logs` index. Before indexing, the
`paperless-container-logs` [ingest pipeline](https://www.elastic.co/docs/reference/enrich-pipelines/ingest-pipelines)
transforms each event. The pipeline is loaded at startup by the one-shot
`elasticsearch-bootstrap` service (definition in
`infra/elasticsearch/pipelines/`), which also loads the index template; the
one-shot `kibana-bootstrap` service (definition in `infra/kibana/`) imports the
predefined Kibana data views and dashboard. The pipeline parses each Spring
Boot log line into
structured ECS fields - `log.level`, `log.logger`, `log.thread.name`,
`http.request.id`, and `trace.id` - and tags lines that don't match the Spring
Boot format with `paperless-log-unparsed`.

The **`apm-server`** service provides distributed tracing
(OpenTelemetry/APM). Both the backend and the worker create spans for HTTP
requests, database access, and RabbitMQ publish/consume and export them as OTLP
to the APM server's intake (`OTEL_EXPORTER_OTLP_ENDPOINT`, default
`http://localhost:8200`). The W3C `traceparent` context travels with the OCR
message in the AMQP headers, so the worker's processing joins its publisher's
trace. The original upload HTTP trace is separate because the database outbox
dispatches later without retaining trace context. Use `jobId` and `documentId`
to correlate upload and dispatch. The APM server indexes traces into
**Elasticsearch** as the `traces-apm.*` data streams. Logs inside an active span
carry the W3C trace ID: `trace_id` in console output, and `trace.id` in worker
ECS JSON. Container ingestion also normalizes it to `trace.id`; startup logs
have no active trace. Browse the traces in Kibana's *Observability → APM* app
(http://localhost:5601), or alongside the logs in *Analytics → Discover* with
the `traces-apm.*` data view.

Worker behaviour is configured with `OCR_WORKER_ENABLED`, `OCR_TESSERACT_LANGUAGES`,
`OCR_DPI`, `OCR_PROCESS_TIMEOUT`, `OCR_FINAL_STATUS`, `OCR_LEASE_DURATION`, `OCR_RETRY_DELAY`, `OCR_MAX_ATTEMPTS`,
`GENAI_WORKER_ENABLED`, `OPENAI_API_KEY`, `OPENAI_BASE_URL`, `OPENAI_MODEL`, `OPENAI_TEMPERATURE`,
`GENAI_MAX_INPUT_CHARACTERS`, `GENAI_DISPATCH_ENABLED`, `GENAI_DISPATCH_DELAY`, `GENAI_LEASE_DURATION`,
`GENAI_RETRY_DELAY`, `GENAI_MAX_ATTEMPTS`, `ELASTICSEARCH_HOST`, `ELASTICSEARCH_PORT`, `ELASTIC_USER`,
`ELASTIC_PASSWORD`, `OCR_INDEX_NAME`, `OCR_WORKER_LOG_FILE`, `GENAI_WORKER_LOG_FILE`, and `OTEL_EXPORTER_OTLP_ENDPOINT`.

For a native backend, configure `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USER`,
and `RABBITMQ_PASS`; Docker Compose supplies the broker hostname automatically.
`OCR_DISPATCH_ENABLED` controls background publishing and `OCR_DISPATCH_DELAY`
sets its polling delay in milliseconds (default `1000`). The publisher waits up
to five seconds for confirmation. Exchange, queue, routing key, and confirmation
timeout can also be overridden through `paperless.ocr.*` Spring properties.

The regular backend test suite runs without RabbitMQ. To run the isolated live
broker check as well, from `paperless-backend` with broker credentials configured:

```bash
PAPERLESS_RABBITMQ_TEST=true ./gradlew test --tests '*RabbitOcrMessagePublisherIntegrationTest'
```

### Access-Log Processing (`schedule-service`)

The **`schedule-service`** application (`schedule-service`) periodically scans a
drop folder for XML access logs and processes them with Spring Batch: the
scheduler launches the `accessLogJob` on each cron tick, and a chunk-oriented
step reads pending files (`AccessLogFileItemReader`), parses each `<entry>` with
the hardened JDK DOM parser (`AccessLogFileItemProcessor`), and records one
history row per entry in the `access_log_history` table (created by Flyway
migration `V7`) plus deletes the file (`AccessLogHistoryItemWriter`). Files are
processed in configurable chunks (`SCHEDULE_CHUNK_SIZE`, default `10`); each
chunk commits in its own transaction and files are deleted only after their
chunk's commit. Job metadata is kept in memory (`ResourcelessJobRepository`), so
no `BATCH_*` tables are needed in the shared schema. The schema is owned by the
backend; the service validates its JPA mapping at startup and must start after
the backend.

```xml
<access-log>
    <entry>
        <timestamp>2026-12-11T10:15:30Z</timestamp>
        <username>alice</username>
        <action>DOCUMENT_VIEWED</action>
        <resource>documents/abc</resource>
        <ip-address>10.0.0.5</ip-address>
    </entry>
</access-log>
```

`timestamp`, `username`, and `action` are required; `resource` and `ip-address`
are optional. History is written before the file is deleted, so a crash between
the two re-processes the file rather than losing the log. Unparsable files stay
in the folder and are logged at `WARN` for inspection.

Behaviour is configured with `SCHEDULE_SERVICE_ENABLED` (default `true`),
`SCHEDULE_CRON` (Spring cron, default `0 */5 * * * *` - every five minutes),
`ACCESS_LOG_DIR` (Compose mounts the shared `access-logs` volume at
`/var/log/paperless/access-logs`), `SCHEDULE_FILENAME_PATTERNS` (comma-separated
glob patterns, default `access-*.xml`), `SCHEDULE_CHUNK_SIZE` (files per batch
chunk, default `10`), and `SCHEDULE_SERVICE_LOG_FILE`.
The XML parser rejects DTDs and external entities.

---

### 4. Viewing Logs & Status

Check running container status:
```bash
docker compose --env-file .env.local ps
```

Follow container logs:
```bash
docker compose --env-file .env.local logs -f
```

A predefined **[Paperless] Logs** dashboard (open *Analytics → Dashboards*, or
<http://localhost:5601/app/dashboards#/view/paperless-logs-dashboard>) summarizes
the application logs: log-event/error/trace-ID/document metrics per time range,
log events over time split by level, events per service, the noisiest loggers,
the worker's OCR activity, and a table of the latest ERROR-level application
logs. It is imported at startup by the one-shot `kibana-bootstrap` service from
`infra/kibana/saved-objects/` (regenerate that bundle after changing it with
`python3 infra/kibana/generate-saved-objects.py`).

The same startup peers create the `paperless-container-logs`,
`paperless-worker-logs-*`, `paperless-documents`, and `traces-apm.*` data
views, so you can also browse ad hoc in *Analytics → Discover* without creating
anything. In the
`paperless-container-logs` view you can filter on the parsed `log.level` and
`log.logger` fields.

Browse traces in the same Kibana UI: open *Observability → APM* for the trace
waterfall views, or open *Analytics → Discover* with the `traces-apm.*` data
view and filter by a log entry's `trace_id` to see that trace's indexed span
documents.

---

### 5. Stopping the Stack

Stop all running containers:
```bash
docker compose --env-file .env.local down
```

To stop and remove all volumes (including database data):
```bash
docker compose --env-file .env.local down -v
```

The REST API uses the `/api/v1` path prefix. See [API versioning](docs/api-versioning.md) for the version policy.
