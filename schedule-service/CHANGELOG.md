# Changelog

All notable changes to the Paperless schedule service are documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [0.0.1-SNAPSHOT]

### Added
- Access-log processing now runs as a Spring Batch job (`accessLogJob`): a chunk-oriented
  step reads pending files, parses them, writes history rows, and deletes the file after
  its chunk transaction commits. Chunk size is configurable via `SCHEDULE_CHUNK_SIZE`
  (default `10`). Job metadata stays in memory (`ResourcelessJobRepository`), so no
  `BATCH_*` tables are added to the shared schema.
- Schedule service that periodically scans a configurable drop folder for XML access logs
  (Spring `@Scheduled`, cron via `SCHEDULE_CRON`), parses each `<entry>` with the hardened
  JDK DOM parser, writes one `access_log_history` row per entry, and deletes the file
  after processing. Filename selection is configurable through glob patterns
  (`SCHEDULE_FILENAME_PATTERNS`). Unparsable files remain in the folder and are logged
  at `WARN`. The table schema is owned by the backend's Flyway migration `V7`.
