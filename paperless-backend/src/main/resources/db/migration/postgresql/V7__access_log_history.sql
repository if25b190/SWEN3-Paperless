-- Access log processing history written by the schedule-service: one row per
-- access log entry parsed from an XML access-log file. The schedule-service
-- owns no schema; this migration creates the table it validates against.
CREATE TABLE access_log_history (
    id uuid NOT NULL,
    source_file varchar(255) NOT NULL,
    username varchar(255) NOT NULL,
    action varchar(100) NOT NULL,
    resource varchar(255),
    ip_address varchar(45),
    logged_at timestamp(6) with time zone NOT NULL,
    processed_at timestamp(6) with time zone NOT NULL,
    created_at timestamp(6) with time zone NOT NULL,
    updated_at timestamp(6) with time zone NOT NULL,
    version bigint NOT NULL,
    CONSTRAINT pk_access_log_history PRIMARY KEY (id)
);

CREATE INDEX ix_access_log_history_logged_at ON access_log_history (logged_at);
CREATE INDEX ix_access_log_history_source_file ON access_log_history (source_file);
