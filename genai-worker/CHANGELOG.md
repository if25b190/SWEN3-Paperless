# Changelog

All notable changes to the Paperless GenAI worker are documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [0.0.2-SNAPSHOT]

### Changed
- Engine switched to the OpenAI API format (`OpenAiGenaiEngine`, `OPENAI_*` env vars) against Mistral's OpenAI-compatible endpoint.

## [0.0.1-SNAPSHOT]

### Added
- Initial `genai-worker` Spring Boot application consuming `GenaiRequest` messages from `paperless.genai.requests`, summarizing OCR-extracted text via Mistral AI (`MistralGenaiEngine`), and publishing `GenaiResult` messages to `paperless.genai.results`.
- OpenAPI-generated `GenaiRequestDTO` contract, MapStruct `GenaiRequestMapper`, validated configuration properties (`GenaiMessagingProperties`, `GenaiWorkerProperties`), and OpenTelemetry + ECS structured logging support.
- ERROR-level failure logging: the listener logs rejected requests (`requestRejected`) and processing failures (`processFailed`) with job, document, and attempt IDs plus exception type, cause type, and stack trace; the processing service logs engine failures with the same context, including API failure cause types.
- Exception hierarchy migrated to the shared `AppException` pattern (`sealed class AppException` + `AppErrorMessage`): `GenaiEngineException` became `InternalServerException`/`GenaiJobInvalidException`, and `GenaiResultPublishException` became `GenaiPublishException`; the engine and messaging layer now throw the concrete `AppException` subtypes.
