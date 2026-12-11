CREATE TABLE IF NOT EXISTS execution_history (
    id UUID PRIMARY KEY,
    execution_id UUID NOT NULL,
    job_id UUID NOT NULL,
    state VARCHAR(20) NOT NULL,
    error VARCHAR(2000),
    occurred_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_history_job ON execution_history(job_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_history_execution ON execution_history(execution_id);
