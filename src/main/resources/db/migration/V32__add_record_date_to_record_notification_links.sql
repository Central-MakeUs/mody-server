-- 댓글·버디 식사·운동 알림 link에 기록 날짜를 date 쿼리로 붙인다(#331).
-- 앱은 날짜별 피드에서 기록 상세로 들어가므로 날짜가 필요하다. 기록 날짜는 올린 날(uploaded_at의 날짜, KST)이다.
-- 그룹 경로(/groups/{groupId}/records/{recordId})만 대상이다. 8~9월 초기 형식(/records/{recordId})은 그룹이 없어 그대로 둔다.
UPDATE notification n
JOIN activity_record r ON r.id = n.reference_id
SET n.link = CONCAT(n.link, '?date=', DATE_FORMAT(r.uploaded_at, '%Y-%m-%d'))
WHERE n.notification_type IN ('COMMENT_CREATED', 'BUDDY_MEAL_RECORDED', 'BUDDY_EXERCISE_RECORDED')
  AND n.reference_type = 'RECORD'
  AND n.link LIKE '/groups/%/records/%'
  AND n.link NOT LIKE '%?%';
