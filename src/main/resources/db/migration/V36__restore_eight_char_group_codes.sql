UPDATE mody_group
SET code = legacy_code,
    legacy_code = NULL
WHERE legacy_code IS NOT NULL;
