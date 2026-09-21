-- Google subject migration for the existing MySQL users table.
-- Run the preflight query and take a backup before applying the forward migration.

-- Preflight: confirm the column and unique index do not already exist.
SELECT COUNT(*) AS existing_column
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND table_name = 'users'
  AND column_name = 'google_subject';

SELECT COUNT(*) AS existing_index
FROM information_schema.statistics
WHERE table_schema = DATABASE()
  AND table_name = 'users'
  AND index_name = 'uk_users_google_subject';

-- Forward migration: execute only when both preflight counts are 0.
ALTER TABLE users
    ADD COLUMN google_subject VARCHAR(255) NULL
        COMMENT 'Stable Google OIDC subject linked to the user';

ALTER TABLE users
    ADD UNIQUE INDEX uk_users_google_subject (google_subject);

-- Verification.
SHOW CREATE TABLE users;

-- Rollback (manual, only after confirming no linked accounts remain):
-- ALTER TABLE users DROP INDEX uk_users_google_subject;
-- ALTER TABLE users DROP COLUMN google_subject;
