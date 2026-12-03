# 클린 코드 규칙

| 항목 | 값 |
| --- | --- |
| 상태 | Accepted |
| 관련 | ADR-0003, ADR-0004 |
| 작성일 | 2026-12-02 |

새로 쓰는 코드와 손대는 코드에 적용한다. 기존 코드를 한 번에 고치지 않는다. 기능을 수정할 때 그 메서드부터 맞춘다.
사람과 AI 에이전트 모두 이 문서를 따른다.

## 1. 도메인이 자기 규칙을 가진다

ADR-0004의 "엔티티와 도메인 모델 통합"을 코드 수준으로 구체화한다.

### 1.1 무엇을 엔티티에 두는가

엔티티 자신의 상태만으로 판단하거나 바꿀 수 있는 규칙은 엔티티 메서드로 둔다.

| 종류 | 예 | 두는 곳 |
| --- | --- | --- |
| 생성 규칙 | 식단 기록은 메뉴와 식사 시간이 있어야 한다 | 정적 팩터리 `ActivityRecord.meal(...)` |
| 상태 전이 | 진행 중인 챌린지만 완료할 수 있다 | `groupChallenge.complete(at)` |
| 상태 질문 | 이 기록의 작성자인가 | `record.isWrittenBy(memberId)` |
| 파생 값 | 그룹 닉네임이 없으면 회원 닉네임을 쓴다 | `groupMember.displayName(member)` |
| 불변식 | 같은 날 걸음 수는 줄어들지 않는다 | `stepRecord.updateStepCount(count)` |

서비스에서 `entity.getX()`를 꺼내 조건문을 쓰고 있다면 그 조건은 엔티티로 옮길 후보다.

```java
// 나쁨: 규칙이 서비스에 있다
if (!memberId.equals(record.getMemberId())) {
    throw new GeneralException(ErrorStatus.RECORD_NOT_FOUND);
}

// 좋음: 엔티티에게 묻는다
if (!record.isWrittenBy(memberId)) {
    throw new GeneralException(ErrorStatus.RECORD_NOT_FOUND);
}
```

### 1.2 값 객체

함께 다니는 값이나 자체 규칙이 있는 값은 `@Embeddable` 값 객체로 묶는다.

- 함께 다니는 값: 이미지 크롭 `x, y, width, height`는 `ImageCrop`으로 묶는다.
- 규칙이 있는 값: 범위나 형식이 있는 값(목표 체중, 닉네임)은 생성 시 검증한다.
- 값 객체는 불변이다. 바꿀 때는 새 객체를 만든다.

### 1.3 여러 엔티티에 걸친 규칙

엔티티는 다른 애그리거트를 id로 참조한다(ADR-0003). 그래서 한 엔티티만으로 판단할 수 없는 규칙이 있다.

- 두 엔티티를 인자로 받아 판단할 수 있으면 한쪽 엔티티 메서드로 둔다. 예: `groupMember.displayName(member)`.
- 저장소 조회가 필요하면 애플리케이션 서비스가 조회하고, 판단은 엔티티나 도메인 서비스에 맡긴다.
- 도메인 서비스는 `{feature}/domain`에 두고 저장소에 의존하지 않는다.

### 1.4 규칙 위반은 엔티티가 예외로 알린다

- 엔티티와 값 객체는 규칙을 어기면 `GeneralException(ErrorStatus)`를 던진다. 도메인 전용 예외를 따로 두지 않는다.
- 예외 코드는 기존 `ErrorStatus`를 쓴다. 서비스가 같은 검증을 한 번 더 하지 않는다.

### 1.5 엔티티가 하지 않는 일

- 저장소, 외부 API, 알림, 이벤트 발행을 직접 호출하지 않는다.
- 현재 시각을 직접 구하지 않는다. `LocalDateTime.now()`는 서비스에서 구해 인자로 넘긴다. `Clock` 빈은 아직 두지 않는다.
- setter를 열지 않는다. 값 변경은 의도가 드러나는 메서드로 한다(`leave`, `complete`, `updateDisplayNickname`).
- `@Getter`는 허용한다. 응답 DTO 변환에 필요하다. 단, getter로 꺼내서 판단하는 코드는 1.1 기준으로 본다.

## 2. 서비스는 흐름만 보인다

애플리케이션 서비스는 트랜잭션 경계, 조회와 저장, 다른 기능 호출만 맡는다.

### 2.1 public 메서드는 목차처럼

public 메서드는 위에서 아래로 "무엇을 하는가"만 읽혀야 한다. 한 줄에 한 단계를 쓴다. "어떻게"는 private 메서드나 엔티티로 내린다.

```java
@Transactional
public RecordCreateResult createRecord(Long memberId, RecordCreateCommand command) {
    Member member = getMember(memberId);
    List<GroupMember> joinedGroups = getJoinedGroupsOrThrow(memberId);

    ActivityRecord record = activityRecordRepository.save(command.toEntity(idGenerator.nextId(), memberId, now()));
    shareToGroups(record, joinedGroups);
    notifyBuddies(record, joinedGroups, member);
    requestImageVariant(record);

    return RecordCreateResult.of(record, joinedGroups);
}
```

### 2.2 private 메서드 배치

- public 메서드 바로 아래에, 호출 순서대로 둔다. 읽는 사람이 위에서 아래로 따라가게 한다.
- 여러 public 메서드가 같이 쓰는 private 메서드는 클래스 아래쪽에 모은다.

## 3. 메서드

| 항목 | 기준 |
| --- | --- |
| 길이 | 20줄 이하를 목표로 한다. 30줄을 넘으면 나눈다. |
| 들여쓰기 | 메서드 본문 기준 2단계 이하. 넘으면 early return이나 메서드 추출로 줄인다. |
| 인자 | 4개 이하. 넘으면 Command나 값 객체로 묶는다. 엔티티 생성자와 정적 팩터리(id와 필드를 그대로 받는 생성 경로), 외부 API 형식을 그대로 옮긴 Feign 클라이언트는 예외다. |
| 추상화 수준 | 한 메서드 안에서 섞지 않는다. 흐름을 말하는 줄과 필드를 하나씩 다루는 줄을 같이 두지 않는다. |
| 부수 효과 | 이름에 드러나지 않는 저장, 알림, 삭제를 하지 않는다. |

- 반복되는 null 검사나 삼항 연산자는 메서드나 값 객체로 뺀다.
- 위치 인자로 `null`을 넘기지 않는다. 의미가 다른 생성 경로는 정적 팩터리를 나눈다.
- `switch`로 타입별 분기를 반복하면 enum 메서드나 다형성을 먼저 검토한다.

## 4. 이름

메서드 이름만 이어 읽어도 흐름이 보여야 한다.

| 형태 | 의미 | 예 |
| --- | --- | --- |
| `getXxx` | 반드시 있다. 없으면 예외 | `getMember` |
| `getXxxOrThrow` | 조건까지 확인하고 없으면 예외 | `getJoinedGroupsOrThrow` |
| `findXxx` | 없을 수 있다. `Optional`이나 빈 목록 | `findImageVariants` |
| `validateXxx` | 확인만 하고 반환하지 않는다. 실패하면 예외 | `validateGroupMembership` |
| `isXxx`, `hasXxx`, `canXxx` | boolean 질문 | `isWrittenBy`, `canComplete` |
| `toXxx`, `of`, `from` | 변환 | `toResult`, `RecordCreateResult.of` |
| 동사 + 대상 | 행위 | `shareToGroups`, `notifyBuddies` |

- 축약어를 쓰지 않는다(`gm`, `rec`). 도메인 용어는 ERD와 LLD의 용어를 쓴다.
- boolean 변수와 메서드는 질문 형태로 쓴다.

## 5. Command와 Result

- 서비스 입력은 Command, 출력은 Result record로 받는다. API 요청/응답 DTO와 분리한다(ADR-0004).
- Command는 입력 형식 검증만 하고, 엔티티 생성은 `toEntity(...)`가 맡는다. 비즈니스 규칙 검증은 엔티티가 한다.
- Result는 `of(entity, ...)`나 `from(entity)`로 만든다. 서비스 안에서 필드를 하나씩 채우지 않는다.
- 위치: `{feature}/application/dto/`에 유스케이스별 파일로 둔다. 서비스 파일 안에 중첩 record로 두지 않는다.
- 예외: 관리자 조회 전용 서비스의 결과 record(`Page`, `Item`, `Detail` 등)는 서비스 안에 중첩으로 둔다. 서비스마다 이름이 겹쳐 꺼내면 접두어만 늘어난다.

## 6. 조회와 검증

- `repository.findById(id).filter(...).orElseThrow(...)` 체인은 이름 붙은 메서드로 감싼다.
- 권한·소유 판단은 엔티티 메서드로 하고, 서비스는 예외만 결정한다.
- 조회 전용 서비스(관리자 통계, `JdbcTemplate` 읽기 쿼리)는 1장 대상이 아니다. 3·4장만 적용한다.

## 7. 적용과 검사

- 리뷰에서 이 문서의 절 번호로 지적한다. 예: "3장 들여쓰기", "1.1 상태 질문".
- 숫자로 잴 수 있는 3장 기준은 Checkstyle로 검사한다. 위반이 하나라도 있으면 빌드가 실패한다(2026-12-03, 기존 위반 정리 후 전환).
- 테스트 커버리지는 JaCoCo 리포트로 CI 작업 요약에 남긴다. 기준치는 아직 두지 않는다.
- 이 문서와 다르게 써야 하면 PR 본문에 이유를 적는다.
