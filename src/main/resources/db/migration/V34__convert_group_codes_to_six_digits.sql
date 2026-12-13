ALTER TABLE mody_group
    ADD COLUMN legacy_code VARCHAR(8) NULL,
    ADD UNIQUE INDEX idx_mody_group_legacy_code (legacy_code);

-- Generate distinct candidates from a permutation of the six-digit code space.
-- Considering as many candidates as there are groups leaves enough after excluding occupied codes.
CREATE TEMPORARY TABLE group_code_backfill AS
WITH digits AS (
    SELECT 0 AS digit UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
    UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9
),
numbers AS (
    SELECT a.digit + 10 * b.digit + 100 * c.digit + 1000 * d.digit + 10000 * e.digit + 100000 * f.digit AS n
    FROM digits a CROSS JOIN digits b CROSS JOIN digits c CROSS JOIN digits d CROSS JOIN digits e CROSS JOIN digits f
),
settings AS (
    SELECT COUNT(*) AS group_count, FLOOR(RAND() * 1000000) AS code_offset
    FROM mody_group
),
candidates AS (
    SELECT LPAD(MOD(n * 7919 + code_offset, 1000000), 6, '0') AS code
    FROM numbers CROSS JOIN settings
    WHERE n < group_count
),
available_codes AS (
    SELECT candidate.code, ROW_NUMBER() OVER (ORDER BY RAND()) AS row_num
    FROM candidates candidate
    LEFT JOIN mody_group occupied ON occupied.code = candidate.code
    WHERE occupied.id IS NULL
),
legacy_groups AS (
    SELECT id, code AS legacy_code, ROW_NUMBER() OVER (ORDER BY id) AS row_num
    FROM mody_group
    WHERE code NOT REGEXP '^[0-9]{6}$'
)
SELECT legacy_groups.id, legacy_groups.legacy_code, available_codes.code
FROM legacy_groups LEFT JOIN available_codes USING (row_num);

-- The non-null code column makes insufficient capacity fail the entire update.
UPDATE mody_group AS target
JOIN group_code_backfill AS backfill ON target.id = backfill.id
SET target.legacy_code = backfill.legacy_code, target.code = backfill.code;

DROP TEMPORARY TABLE group_code_backfill;
