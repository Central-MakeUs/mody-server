# LLD-0041: 마이페이지 목표 체중 변경 · 공지사항 · 의견 보내기

> Low-Level Design. 이 문서는 해당 기능 구현과 PR 본문의 **오라클(ground truth)** 이다.

| 항목 | 값 |
| --- | --- |
| 상태 | Review |
| Issue | #303 |
| 관련 ADR | - |
| 작성자 | Claude |
| 작성일 | 2026-11-30 |

## 1. 목적 / 배경

마이페이지 개편 시안에 세 기능이 들어갔다.

1. 체중 카드의 "목표 체중 변경"
2. 공지사항 목록 · 상세
3. "모디에게 의견 보내기" 바텀시트

체중 요약 조회와 체중 기록 API는 이미 있다. 목표 체중은 온보딩(`POST /api/v1/onboarding/weight`)에서만 바꿀 수 있었고, 이 API는 현재 체중 기록을 한 건 추가하므로 마이페이지 목표 변경에 쓸 수 없다.
공지는 푸시 발송(LLD-0037)만 있고 앱에 남는 공지사항은 없었다. 의견 수집 기능도 없었다.

## 2. 범위

### In scope

- 목표 체중만 바꾸는 API.
- 공지사항 목록(최신순, 커서) · 상세 API.
- 관리 화면 공지사항 작성 · 수정 · 삭제(`/admin/notices`).
- 의견 보내기 API와 관리 화면 의견함(`/admin/feedbacks`).
- 의견 접수 Slack 알림(#333).

### Out of scope

- 공지사항 푸시 연동, 이미지, 상단 고정, 읽음 표시.
- 의견 답변.
- 체중 카드 "이전 체중"의 의미 변경. 지금은 처음 기록한 체중(`startWeightKg`)이다.

## 3. API

### 목표 체중 변경

```http
PATCH /api/v1/mypage/target-weight
{ "targetWeightKg": 55.5 }
```

- 검증은 온보딩 목표 체중과 같다. 필수, 20.0 이상 300.0 이하, 소수점 둘째 자리까지. 실패하면 `MEMBER306`.
- `member.target_weight_kg`만 바꾸고 `weight_record`는 건드리지 않는다.
- 응답: `{ "targetWeightKg": 55.50 }`. 이후 `GET /api/v1/mypage/weights`에 반영된다.

### 공지사항

```http
GET /api/v1/notices?cursor={noticeId}&size=20
GET /api/v1/notices/{noticeId}
```

- 로그인 회원만 본다. 삭제되지 않은 공지만 id 내림차순(= 등록 순서 역순, Snowflake)으로 보여준다.
- `size` 기본 20, 최대 50. 응답 `nextCursor`는 마지막 항목 id이고 마지막 페이지면 null.
- 게시일 `publishedAt`은 등록 시각(`created_at`)이다. 수정해도 바뀌지 않는다.
- 상세가 없거나 삭제됐으면 `NOTICE302`(404).

### 의견 보내기

```http
POST /api/v1/mypage/feedbacks
{ "feedbackType": "IMPROVEMENT", "content": "..." }
```

| feedbackType | 시안 문구 |
| --- | --- |
| `IMPROVEMENT` | 개선했으면 하는 점이 있어요 |
| `FEATURE_REQUEST` | 새로운 기능을 제안하고 싶어요 |
| `BUG` | 오류가 발생했어요 |
| `OTHER` | 그 외 의견을 남기고 싶어요 |

- 유형 필수, 내용은 앞뒤 공백을 지운 뒤 1~1000자. 실패하면 `MYPAGE304`. 정의되지 않은 유형 문자열은 `COMMON4000`.
- 회원 id와 접수 시각을 함께 저장한다. 같은 내용을 여러 번 보내도 막지 않는다.

### 의견 접수 Slack 알림 (#333)

- 저장이 커밋되면 `FeedbackSubmittedEvent`를 받아 Slack 웹훅으로 보낸다. 롤백되면 보내지 않는다.
- 메시지: 환경(운영은 :speech_balloon:, 그 외는 :test_tube:), 유형 문구, 보낸 사람 닉네임과 회원 id, 내용(인용), 의견 id, 콘솔 의견함 링크.
  회원이 쓴 닉네임 · 내용의 `& < >`는 이스케이프해 Slack 서식 · 멘션으로 해석되지 않게 한다.
- 전송은 별도 스레드에서 하고, 실패는 로그만 남긴다. 의견 저장 응답에는 영향을 주지 않는다.
- 채널은 따로 정하지 않으면 서버 에러 알림 채널이다(2026-12-08 결정). dev에는 에러 웹훅이 없어 보내지 않는다.
- 묶음 전송은 하지 않는다. 의견은 신고보다 드물고 내용마다 따로 읽어야 한다.

| 설정 (`feedback-alert.slack.*`) | 환경변수 | 기본값 | 설명 |
| --- | --- | --- | --- |
| `enabled` | `FEEDBACK_ALERT_ENABLED` | `SLACK_ERROR_ALERT_ENABLED`, 없으면 `false` | 끄면 보내지 않는다 |
| `webhook-url` | `FEEDBACK_ALERT_WEBHOOK_URL` | `SLACK_ERROR_ALERT_WEBHOOK_URL`, 없으면 빈 값 | 비어 있으면 보내지 않는다 |
| `console-base-url` | `FEEDBACK_ALERT_CONSOLE_BASE_URL` | 빈 값 | 콘솔 링크 앞부분. 비어 있으면 링크를 뺀다 |

### 관리 API (관리 세션 또는 `X-Admin-Api-Key`)

| API | 동작 |
| --- | --- |
| `GET /api/v1/admin/notices?cursor&size` | 게시 중인 공지 최신순 |
| `POST /api/v1/admin/notices` | 등록. 제목 1~100자, 내용 1~5000자. 실패 `ADMIN303` |
| `PUT /api/v1/admin/notices/{id}` | 제목 · 내용 수정. 수정자 기록 |
| `DELETE /api/v1/admin/notices/{id}` | 삭제(soft delete). 앱에서 바로 사라진다 |
| `GET /api/v1/admin/feedbacks?type&cursor&size` | 의견 최신순, 유형 필터. 작성자 닉네임과 탈퇴 여부 포함 |

쓰기 요청은 기존 관리 인터셉터가 CSRF, `VIEWER` 차단, 작업 이력 기록을 맡는다.

## 4. 데이터 (V30)

- `notice`: `id`, `title VARCHAR(100)`, `content VARCHAR(5000)`, `created_by`, `updated_by`, BaseEntity 공통 칼럼.
- `feedback`: `id`, `member_id`(인덱스), `feedback_type VARCHAR(30)`, `content VARCHAR(1000)`, BaseEntity 공통 칼럼.

V29(#299 신고 Slack)는 develop에만 있다. 운영 반영 시 V29를 먼저 또는 함께 올려야 Flyway 순서가 맞는다.

## 5. 테스트

- 목표 체중 변경은 목표만 바꾸고 체중 기록 저장소를 호출하지 않는다.
- 목표 체중 범위 밖이면 `MEMBER306`.
- 공지사항은 삭제 글을 빼고 최신순, 커서로 다음 페이지를 이어 준다. 수정 내용이 상세에 보이고 게시일은 유지된다.
- 삭제된 공지 상세는 `NOTICE302`. 빈 제목, 5000자 초과 내용은 `ADMIN303`.
- 의견은 공백을 지워 저장하고, 관리 목록은 최신순 · 유형 필터 · 커서 · 탈퇴 회원 표시가 맞다.
- 유형 없음, 빈 내용, 1000자 초과는 `MYPAGE304`.
- 관리 화면 `/admin/notices`, `/admin/feedbacks`는 운영 화면으로 전달된다.
- 의견 저장 시 접수 이벤트를 발행하고, 커밋된 경우에만 알린다. 알림 실패가 트랜잭션을 깨지 않는다.
- 알림 메시지는 회원 입력을 이스케이프하고, 닉네임 · 콘솔 주소가 없으면 대체 문구를 쓰고 링크를 뺀다.

## 6. 미결정 사항

- 체중 카드 "이전 체중"이 처음 기록인지 직전 기록인지.
