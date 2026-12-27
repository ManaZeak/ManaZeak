-- NULL marks tracks imported before incremental scans. Only successful reads set both fields.
ALTER TABLE track ADD COLUMN file_modified_ns BIGINT, ADD COLUMN file_size BIGINT;

-- Retain explicit tag totals even if only part of the album is available.
ALTER TABLE album ADD COLUMN count_tracks BOOLEAN NOT NULL DEFAULT false,
                  ADD COLUMN count_discs BOOLEAN NOT NULL DEFAULT false;

INSERT INTO scan_step (scan_step_id, label, code)
VALUES (10, 'Scan failed', 'reference.scan_status.failed');

-- A previous crash may have left active rows before the startup cleaner runs.
UPDATE scan_status SET is_active = false, scan_step_id = 10, end_time = CURRENT_TIMESTAMP WHERE is_active;
CREATE UNIQUE INDEX one_active_library_scan ON scan_status (is_active) WHERE is_active;
