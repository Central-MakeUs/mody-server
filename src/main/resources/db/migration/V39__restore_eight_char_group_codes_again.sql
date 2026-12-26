-- 1) V37에서 legacy_code에 백업된 기존 8자리 코드를 code로 복원한다.
UPDATE mody_group
SET code = legacy_code,
    legacy_code = NULL
WHERE legacy_code IS NOT NULL;

-- 2) V37 이후 6자리로 신규 생성된 그룹(legacy_code IS NULL)은 영문 대문자·숫자 8자리 코드로 변환한다.
UPDATE mody_group
SET code = UPPER(SUBSTRING(MD5(CONCAT('mody-v39-', id, '-', code)), 1, 8))
WHERE CHAR_LENGTH(code) != 8;
