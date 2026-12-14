# LLD-0008: 그룹 API

> Low-Level Design. 이 문서는 그룹 API 구현과 PR 본문의 **오라클(ground truth)** 이다.

| 항목 | 값 |
| --- | --- |
| 상태 | Accepted |
| Issue | #30 |
| 관련 ADR | ADR-0003, ADR-0015 |
| 작성자 | Codex |
| 작성일 | 2026-06-28 |

## 1. 목적 / 배경

클라이언트가 그룹을 생성하고, 코드로 참여하고,
내가 속한 그룹과 구성원을 조회할 수 있어야 한다.
랜덤 그룹 코드는 서버가 생성해 중복 사용을 피한다.

## 2. 범위

### In scope

- 인증 회원 기준 그룹 코드 생성, 그룹 생성, 그룹 참여.
- 내 그룹 목록 조회, 그룹 구성원 조회, 그룹 나가기.
- 회원당 참여 그룹 최대 4개 제한.
- 그룹당 참여 회원 최대 8명 제한.
- 그룹 나가기는 `GroupMember` 논리 삭제로 처리.
- 그룹 생성 또는 참여 성공 시 회원의 그룹 온보딩 완료 이력을 저장.
- 그룹 구성원 조회 시 현재 로그인 회원 기준으로 각 구성원의 미확인 기록 수를 함께 응답.

### Out of scope

- 그룹 초대 알림, 그룹 대표 선택, 그룹 삭제, 그룹별 공개 범위 세분화.

## 3. 인터페이스 / API

모든 API는 `Authorization: Bearer {accessToken}`을 사용한다.

```http
GET /api/v1/groups/code
POST /api/v1/groups
POST /api/v1/groups/join
GET /api/v1/groups
PUT /api/v1/groups/order
GET /api/v1/groups/{groupId}/members
DELETE /api/v1/groups/{groupId}/members/me
```

요청 예시:

```json
{
  "name": "모디 그룹"
}
```

```json
{
  "code": "012345"
}
```

### 내 그룹 순서 저장

`PUT /api/v1/groups/order` 요청에 현재 가입 중인 그룹 ID를 원하는 순서대로 모두 보낸다.

```json
{"groupIds":[102,101]}
```

저장 성공 시 HTTP 200을 반환한다. 누락, 중복, 가입하지 않은 그룹 ID가 있으면 HTTP 400을 반환한다.
이후 `GET /api/v1/groups`는 저장한 순서로 응답한다. 순서를 저장하기 전에는 가입 순서대로 반환하고,
이후 가입한 그룹은 저장된 그룹 뒤에 가입 순서대로 표시한다.

## 4. 데이터 모델

- `mody_group`
  - `id`: 내부 그룹 id.
  - `code`: 앞자리 0을 포함할 수 있는 숫자 6자리 문자열.
  - `legacy_code`: 변환 전 코드. 기존 링크의 그룹 조회에 사용한다.
  - `name`: 그룹명, 최대 30자.
- `group_member`
  - `member_id`: 회원 id 논리 참조.
  - `group_id`: 그룹 id 논리 참조.
  - `group_member_status`: `JOINED`, `LEFT`.
  - `display_nickname`, `display_profile_image_key`: 그룹 내 노출용 회원 정보.
    가입 시 회원 정보를 복사하고, 프로필 닉네임 수정 시 현재 참여 중인 그룹의 `display_nickname`은 최신 닉네임으로 동기화한다.
  - `display_order`: 회원별 목록 표시 순서. 저장 전에는 NULL.
  - `joined_at`, `left_at`: 그룹 참여/탈퇴 시각.
- `record_view_history`
  - `viewer_member_id`: 기록을 확인한 회원 id.
  - `group_id`: 그룹 id.
  - `writer_member_id`: 기록 작성자 회원 id.
  - `last_viewed_at`: 해당 작성자의 그룹 기록 상세에 마지막으로 진입한 시각.
- `member`
  - `group_onboarding_completed`: 그룹 생성 또는 참여를 한 번이라도 완료했는지 여부.
    그룹을 모두 나가도 유지해 로그인 후 라우팅 분기에 사용한다.

외래키 제약조건은 사용하지 않고 id 값으로만 참조한다.

## 5. 처리 흐름

1. `@CurrentMember`가 access token에서 회원 id를 추출한다.
2. 생성/참여 API는 회원 존재 여부와 참여 그룹 수 4개 제한을 확인한다.
3. 그룹 코드는 숫자 6자리로 생성하고, 삭제된 그룹을 포함해 기존 코드와 중복되면 다시 생성한다.
   - 그룹 참여 요청은 숫자 6자리 코드와 변환 전 8자리 초대 코드를 모두 받는다.
4. 그룹 생성 시 `mody_group`을 저장하고 생성자를 `group_member`로 함께 저장한다.
5. 그룹 참여 시 코드로 그룹을 찾는다.
6. 이미 참여 중인지, 회원당 그룹 수와 그룹 정원이 초과되지 않았는지 확인한다.
7. 검증을 통과하면 `group_member`를 저장한다.
8. 그룹 생성 또는 참여 성공 시 `member.group_onboarding_completed=true`로 변경한다.
9. 그룹 나가기는 `group_member_status=LEFT`, `left_at`, `deleted_at`, `status=INACTIVE`로 처리한다.
   `group_onboarding_completed`는 변경하지 않는다.
10. 그룹 구성원 조회 시 각 구성원별로 `record_view_history.last_viewed_at` 이후 생성된 활성 기록 수를 계산한다.
    본인 행은 읽음 배지 대상이 아니므로 `unreadRecordCount=0`으로 응답한다.

## 6. 예외 / 에러 처리

- 인증 실패: `AUTH401`~`AUTH405`.
- 요청 검증 실패: `GROUP301`.
- 회원 없음: `MEMBER302`.
- 그룹 없음: `GROUP302`.
- 그룹 코드 생성 실패: `GROUP303`.
- 참여 가능 그룹 수 초과: `GROUP304`.
- 이미 참여 중인 그룹: `GROUP305`.
- 그룹 참여 정보 없음: `GROUP306`.
- 그룹 최대 인원 초과: `GROUP307`.

## 7. 인수조건 (Acceptance Criteria)

- [x] 인증 회원이 랜덤 그룹 코드를 발급받을 수 있다.
- [x] 인증 회원이 그룹을 생성하면 생성자가 그룹 구성원으로 저장된다.
- [x] 인증 회원이 그룹 코드로 그룹에 참여할 수 있다.
- [x] 인증 회원이 참여 중인 그룹 목록과 구성원 목록을 조회할 수 있다.
- [x] 구성원 목록에서 현재 로그인 회원 기준 미확인 기록 수를 확인할 수 있다.
- [x] 인증 회원이 그룹에서 나갈 수 있다.
- [x] 그룹 생성 또는 참여 성공 시 그룹 온보딩 완료 이력이 저장된다.
- [x] 회원당 참여 그룹은 최대 4개로 제한된다.
- [x] 그룹당 참여 회원은 최대 8명으로 제한된다.
- [x] Swagger에 성공/주요 예외 응답이 반영된다.
- [x] `./gradlew build`가 통과한다.

## 8. 영향 범위 / 마이그레이션

- `grouping` 패키지에 service/repository가 추가된다.
- 그룹원 조회 응답에 `unreadRecordCount`가 추가된다.
- 기존 그룹 API stub 응답은 DB 기반 구현으로 교체된다.
- 새 테이블은 기존 엔티티 `mody_group`, `group_member`와 `record_view_history`를 사용한다.

## 9. 미결정 사항 (Open Questions)

- 없음.

## 10. 참고

- `docs/erd/ERD-0001-initial-domain-model.md`
- `docs/adr/ADR-0015-group-member-unread-record-count.md`

### 숫자 초대 코드 전환

- V34는 기존 숫자 6자리 코드를 유지하고, 나머지 그룹에 미사용 숫자 6자리 코드를 배정한다. 변환 전 코드는
  `legacy_code`로 보관하며 그룹 ID와 소속 관계는 그대로 유지한다.
- 전환 배포 전에 앱의 가입 입력과 딥링크에서 숫자 6자리 코드를 문자열로 처리하는지 확인한다.
- 기존 서버는 8자리 코드를 계속 발급하고 6자리 입력을 거부하므로, 전환 시 기존 인스턴스의 그룹 생성·가입을
  일시 중지한 뒤 마이그레이션과 서버 전환을 진행한다.
