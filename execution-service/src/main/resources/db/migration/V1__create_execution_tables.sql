CREATE TABLE IF NOT EXISTS execution_records (
    id UUID PRIMARY KEY,
    execution_id UUID NOT NULL,
    job_id UUID NOT NULL,
    state VARCHAR(20) NOT NULL,
    error VARCHAR(2000),
    started_at TIMESTAMP WITH TIME ZONE,
    finished_at TIMESTAMP WITH TIME ZONE,
    monitoring_published BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_execution_id ON execution_records(execution_id);
