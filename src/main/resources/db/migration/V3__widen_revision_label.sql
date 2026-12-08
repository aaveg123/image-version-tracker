-- OCI revision is an externally supplied label and need not be a 40-character Git SHA.
ALTER TABLE image_versions ALTER COLUMN commit_hash TYPE TEXT;
