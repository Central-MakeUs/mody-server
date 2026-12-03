package cmc.mody.notification.application.event;

import static org.assertj.core.api.Assertions.assertThat;

import cmc.mody.notification.domain.NotificationType;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 키 형식은 운영 데이터 중복 판정에 쓰여서 문자 그대로 고정한다. */
class NotificationDedupeKeyTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);
    private static final Long RECEIVER = 7L;

    @Test
    @DisplayName("그룹 참여 알림은 그룹, 참여자, 수신자로 구분한다.")
    void groupMemberJoined() {
        assertThat(key(NotificationType.GROUP_MEMBER_JOINED, Map.of("groupId", 1L, "joinedMemberId", 2L), "GROUP", 1L))
            .isEqualTo("GROUP_MEMBER_JOINED:GROUP:1:2:7");
    }

    @Test
    @DisplayName("댓글 알림은 댓글과 수신자로 구분한다.")
    void commentCreated() {
        assertThat(key(NotificationType.COMMENT_CREATED, Map.of("commentId", 3L), "RECORD", 9L))
            .isEqualTo("COMMENT_CREATED:COMMENT:3:7");
    }

    @Test
    @DisplayName("버디 기록 알림은 기록과 수신자로 구분한다.")
    void buddyRecorded() {
        assertThat(key(NotificationType.BUDDY_MEAL_RECORDED, Map.of("recordId", 4L), "RECORD", 4L))
            .isEqualTo("BUDDY_MEAL_RECORDED:RECORD:4:7");
        assertThat(key(NotificationType.BUDDY_EXERCISE_RECORDED, Map.of("recordId", 4L), "RECORD", 4L))
            .isEqualTo("BUDDY_EXERCISE_RECORDED:RECORD:4:7");
    }

    @Test
    @DisplayName("리마인더는 날짜가 없으면 오늘, 종류가 없으면 UNKNOWN으로 구분한다.")
    void reminders() {
        assertThat(key(NotificationType.MEAL_REMINDER, Map.of("mealType", "LUNCH", "date", "2026-12-01"), "MEMBER", 7L))
            .isEqualTo("MEAL_REMINDER:DATE:7:LUNCH:2026-12-01");
        assertThat(key(NotificationType.MEAL_REMINDER, Map.of(), "MEMBER", 7L))
            .isEqualTo("MEAL_REMINDER:DATE:7:UNKNOWN:2026-12-02");
        assertThat(key(NotificationType.EXERCISE_REMINDER, Map.of("scheduledTime", "07:00"), "MEMBER", 7L))
            .isEqualTo("EXERCISE_REMINDER:DATE:7:07:00:2026-12-02");
    }

    @Test
    @DisplayName("연속 기록 위험 알림은 그룹, 수신자, 날짜로 구분한다.")
    void streakRisk() {
        assertThat(key(NotificationType.GROUP_RECORD_STREAK_RISK, Map.of("groupId", 1L), "GROUP", 1L))
            .isEqualTo("GROUP_RECORD_STREAK_RISK:DATE:1:7:2026-12-02");
    }

    @Test
    @DisplayName("챌린지 완료 알림은 그룹 챌린지와 수신자로 구분한다.")
    void challengeCompleted() {
        assertThat(key(NotificationType.STEP_CHALLENGE_COMPLETED, Map.of("groupId", 1L), "CHALLENGE", 5L))
            .isEqualTo("STEP_CHALLENGE_COMPLETED:CHALLENGE:5:7");
        assertThat(key(NotificationType.WEEKLY_CHALLENGE_COMPLETED, Map.of("groupId", 1L), "CHALLENGE", 6L))
            .isEqualTo("WEEKLY_CHALLENGE_COMPLETED:CHALLENGE:6:7");
    }

    @Test
    @DisplayName("그 밖의 알림은 참조 종류, 참조 id, 수신자로 구분한다.")
    void defaultKey() {
        assertThat(key(NotificationType.COMMENT, Map.of(), "RECORD", 8L))
            .isEqualTo("COMMENT:RECORD:8:7");
    }

    @Test
    @DisplayName("콕 찌르기 키와 예전 형식 키는 BuddyNudgeDedupeKey 규칙을 그대로 쓴다.")
    void buddyNudge() {
        NotificationRequestedEvent event = event(
            NotificationType.BUDDY_NUDGE,
            Map.of("groupId", 1L, "senderMemberId", 2L, "date", "2026-12-01"),
            "GROUP",
            1L
        );

        assertThat(NotificationDedupeKey.create(event, RECEIVER, TODAY))
            .isEqualTo(cmc.mody.notification.application.BuddyNudgeDedupeKey.create(1L, 2L, RECEIVER, "2026-12-01"));
        assertThat(NotificationDedupeKey.legacyBuddyNudge(event, RECEIVER, TODAY))
            .isEqualTo(cmc.mody.notification.application.BuddyNudgeDedupeKey.legacy(2L, RECEIVER, "2026-12-01"));
    }

    private String key(NotificationType type, Map<String, Object> payload, String referenceType, Long referenceId) {
        return NotificationDedupeKey.create(event(type, payload, referenceType, referenceId), RECEIVER, TODAY);
    }

    private NotificationRequestedEvent event(
        NotificationType type,
        Map<String, Object> payload,
        String referenceType,
        Long referenceId
    ) {
        return NotificationRequestedEvent.immediate(type, payload, referenceType, referenceId);
    }
}
