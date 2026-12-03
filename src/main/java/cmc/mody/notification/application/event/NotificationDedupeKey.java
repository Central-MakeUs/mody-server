package cmc.mody.notification.application.event;

import cmc.mody.notification.application.BuddyNudgeDedupeKey;
import cmc.mody.notification.application.NotificationPayload;
import java.time.LocalDate;
import java.util.Map;

/**
 * 알림 중복 키. 같은 키의 알림은 한 번만 만든다(ADR-0012).
 * 키 형식은 운영 데이터와 맞물려 있어 바꾸지 않는다.
 */
final class NotificationDedupeKey {
    private static final String SEPARATOR = ":";

    private NotificationDedupeKey() {
    }

    static String create(NotificationRequestedEvent event, Long receiverMemberId, LocalDate today) {
        Map<String, Object> payload = event.payload();
        String type = event.type().name();
        String receiver = receiverMemberId.toString();
        return switch (event.type()) {
            case GROUP_MEMBER_JOINED -> join(type, "GROUP", longValue(payload, "groupId"),
                longValue(payload, "joinedMemberId"), receiver);
            case COMMENT_CREATED -> join(type, "COMMENT", longValue(payload, "commentId"), receiver);
            case BUDDY_MEAL_RECORDED, BUDDY_EXERCISE_RECORDED ->
                join(type, "RECORD", longValue(payload, "recordId"), receiver);
            case MEAL_REMINDER -> join(type, "DATE", receiver,
                valueOrDefault(payload, "mealType", "UNKNOWN"), date(payload, today));
            case EXERCISE_REMINDER -> join(type, "DATE", receiver,
                valueOrDefault(payload, "scheduledTime", "UNKNOWN"), date(payload, today));
            case GROUP_RECORD_STREAK_RISK -> join(type, "DATE", longValue(payload, "groupId"), receiver,
                date(payload, today));
            case BUDDY_NUDGE -> buddyNudge(payload, receiverMemberId, today);
            case STEP_CHALLENGE_COMPLETED, WEEKLY_CHALLENGE_COMPLETED ->
                join(type, "CHALLENGE", String.valueOf(event.referenceId()), receiver);
            default -> join(type, String.valueOf(event.referenceType()), String.valueOf(event.referenceId()), receiver);
        };
    }

    /** 그룹 구분이 없던 예전 콕 찌르기 키. 이미 보낸 알림과 겹치는지 볼 때만 쓴다. */
    static String legacyBuddyNudge(NotificationRequestedEvent event, Long receiverMemberId, LocalDate today) {
        Map<String, Object> payload = event.payload();
        return BuddyNudgeDedupeKey.legacy(
            NotificationPayload.requireLong(payload, "senderMemberId"),
            receiverMemberId,
            date(payload, today)
        );
    }

    private static String buddyNudge(Map<String, Object> payload, Long receiverMemberId, LocalDate today) {
        return BuddyNudgeDedupeKey.create(
            NotificationPayload.requireLong(payload, "groupId"),
            NotificationPayload.requireLong(payload, "senderMemberId"),
            receiverMemberId,
            date(payload, today)
        );
    }

    private static String join(String... parts) {
        return String.join(SEPARATOR, parts);
    }

    private static String longValue(Map<String, Object> payload, String key) {
        return NotificationPayload.requireLong(payload, key).toString();
    }

    private static String valueOrDefault(Map<String, Object> payload, String key, String defaultValue) {
        return String.valueOf(payload.getOrDefault(key, defaultValue));
    }

    private static String date(Map<String, Object> payload, LocalDate today) {
        return valueOrDefault(payload, "date", today.toString());
    }
}
