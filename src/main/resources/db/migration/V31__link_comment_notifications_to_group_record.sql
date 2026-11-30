-- 댓글 알림 link를 댓글이 달린 그룹의 기록 상세로 바꾼다(#305).
-- dedupe_key(COMMENT_CREATED:COMMENT:{commentId}:{receiver})로 댓글을 찾아 group_id를 채운다.
-- 8~9월 초기 형식(COMMENT_CREATED:RECORD:...)은 댓글을 특정할 수 없어 기존 /records/{recordId}를 유지한다.
UPDATE notification n
JOIN record_comment c
    ON c.id = CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(n.dedupe_key, ':', 3), ':', -1) AS UNSIGNED)
SET n.link = CONCAT('/groups/', c.group_id, '/records/', c.record_id)
WHERE n.notification_type = 'COMMENT_CREATED'
  AND n.dedupe_key LIKE 'COMMENT_CREATED:COMMENT:%'
  AND n.link = CONCAT('/records/', c.record_id);
