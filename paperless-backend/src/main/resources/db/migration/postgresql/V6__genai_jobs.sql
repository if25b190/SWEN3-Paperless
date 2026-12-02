CREATE TABLE genai_jobs (
    id uuid NOT NULL,
    document_id uuid NOT NULL,
    ocr_content text NOT NULL,
    attempt_id uuid,
    attempts integer NOT NULL DEFAULT 0,
    available_at timestamp(6) with time zone NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at timestamp(6) with time zone NOT NULL,
    updated_at timestamp(6) with time zone NOT NULL,
    version bigint NOT NULL,
    CONSTRAINT pk_genai_jobs PRIMARY KEY (id),
    CONSTRAINT uq_genai_jobs_document UNIQUE (document_id),
    CONSTRAINT fk_genai_jobs_document FOREIGN KEY (document_id) REFERENCES documents (id) ON DELETE CASCADE
);

CREATE INDEX ix_genai_jobs_available_at ON genai_jobs (available_at, created_at);

INSERT INTO genai_jobs (id, document_id, ocr_content, created_at, updated_at, version)
SELECT gen_random_uuid(), d.id, COALESCE(d.ocr_content, ''), CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0
FROM documents d
WHERE d.status = 'GENAI_IN_PROGRESS'
ON CONFLICT (document_id) DO NOTHING;
