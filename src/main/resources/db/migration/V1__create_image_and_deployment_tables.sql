-- Idempotent DDL also supports an existing local database created by the earlier project version.
CREATE TABLE IF NOT EXISTS image_versions (
    id BIGSERIAL PRIMARY KEY,
    image_name VARCHAR(500) NOT NULL,
    tag VARCHAR(255),
    version TEXT,
    image_id TEXT,
    repo_digest TEXT,
    version_type VARCHAR(30),
    commit_hash VARCHAR(255),
    image_created_at TIMESTAMPTZ,
    timestamp TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_image_versions_name ON image_versions(image_name);
CREATE INDEX IF NOT EXISTS idx_image_versions_timestamp ON image_versions(timestamp);

CREATE TABLE IF NOT EXISTS deployments (
    id BIGSERIAL PRIMARY KEY,
    deployment_id VARCHAR(255) NOT NULL,
    service_name VARCHAR(255) NOT NULL,
    environment VARCHAR(255) NOT NULL,
    image_version_id BIGINT,
    status VARCHAR(30) NOT NULL,
    deployed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Older project versions stored image fields directly on deployments. Keep those columns
-- untouched and add the normalized relationship for new records.
ALTER TABLE deployments ADD COLUMN IF NOT EXISTS image_version_id BIGINT;
CREATE UNIQUE INDEX IF NOT EXISTS uk_deployment_id ON deployments(deployment_id);
CREATE INDEX IF NOT EXISTS idx_deployments_service ON deployments(service_name);
CREATE INDEX IF NOT EXISTS idx_deployments_environment ON deployments(environment);
CREATE INDEX IF NOT EXISTS idx_deployments_deployed_at ON deployments(deployed_at);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_deployments_image_version'
    ) THEN
        ALTER TABLE deployments
            ADD CONSTRAINT fk_deployments_image_version
            FOREIGN KEY (image_version_id) REFERENCES image_versions(id);
    END IF;
END $$;
