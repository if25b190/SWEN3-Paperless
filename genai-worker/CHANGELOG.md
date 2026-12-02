# Changelog

All notable changes to the Paperless GenAI worker are documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [0.0.1-SNAPSHOT]

### Added
- Initial `genai-worker` Spring Boot application consuming `GenaiRequest` messages from `paperless.genai.requests`, summarizing OCR-extracted text via Mistral AI (`MistralGenaiEngine`), and publishing `GenaiResult` messages to `paperless.genai.results`.
- OpenAPI-generated `GenaiRequestDTO` contract, MapStruct `GenaiRequestMapper`, validated configuration properties (`GenaiMessagingProperties`, `GenaiWorkerProperties`), and OpenTelemetry + ECS structured logging support.
