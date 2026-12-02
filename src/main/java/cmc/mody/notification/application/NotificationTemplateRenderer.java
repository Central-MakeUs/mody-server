package cmc.mody.notification.application;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.notification.domain.NotificationType;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class NotificationTemplateRenderer {
    private final NotificationPushProperties pushProperties;

    public NotificationTemplateRenderer(NotificationPushProperties pushProperties) {
        this.pushProperties = pushProperties;
    }

    public NotificationTemplate render(NotificationType type, Map<String, Object> payload) {
        NotificationTemplate template = switch (type) {
            case GROUP_MEMBER_JOINED -> groupMemberJoined(payload);
            case EXERCISE_REMINDER -> new NotificationTemplate("운동할 시간!", "오운완 사진 찍어서 기록해주세요.");
            case MEAL_REMINDER -> new NotificationTemplate("식사할 시간!", "오늘은 어떤 식사를 하셨나요? 궁금해요!");
            case COMMENT_CREATED -> new NotificationTemplate(
                nickname(payload) + "님이 댓글을 남겼어요.",
                "어떤 이야기를 남겼는지 확인하러 가요!"
            );
            case GROUP_RECORD_STREAK_RISK -> new NotificationTemplate(
                nickname(payload) + "님 어디가셨나요 ㅠㅠ",
                "오늘 기록하지 않으면 그룹 연속 기록이 깨져요!"
            );
            case BUDDY_NUDGE -> buddyNudge(payload);
            case STEP_CHALLENGE_COMPLETED -> stepChallengeCompleted(payload);
            case WEEKLY_CHALLENGE_COMPLETED -> weeklyChallengeCompleted(payload);
            case BUDDY_MEAL_RECORDED -> new NotificationTemplate(
                nickname(payload) + "님이 식사 기록을 남겼어요!",
                "오늘은 어떤 식사를 했는지 구경해볼까요?"
            );
            case BUDDY_EXERCISE_RECORDED -> new NotificationTemplate(
                nickname(payload) + "님이 운동 기록을 남겼어요!",
                "오늘은 어떤 운동을 했는지 구경해볼까요?"
            );
            default -> throw new GeneralException(ErrorStatus.NOTIFICATION_UNSUPPORTED_TYPE);
        };
        return new NotificationTemplate(pushProperties.applyTitlePrefix(template.title()), template.content());
    }

    private NotificationTemplate groupMemberJoined(Map<String, Object> payload) {
        return new NotificationTemplate(
            NotificationPayload.requireString(payload, "groupName") + "에 새 버디가 참여했어요!",
            nickname(payload) + "님을 환영해주세요."
        );
    }

    private NotificationTemplate buddyNudge(Map<String, Object> payload) {
        String nickname = nickname(payload);
        return new NotificationTemplate(
            nickname + "님이 콕 찔렀어요!",
            nickname + "님의 응원을 받고 얼른 기록해주세요!"
        );
    }

    /** 다음 목적지가 없으면 마지막 챌린지를 끝낸 것이다. */
    private NotificationTemplate stepChallengeCompleted(Map<String, Object> payload) {
        String destination = NotificationPayload.requireString(payload, "destination");
        Object nextDestination = payload.get("nextDestination");
        String content = nextDestination == null
            ? destination + "까지 함께 걸어오다니 멋진걸요?"
            : "다음 목적지 " + nextDestination + "까지 함께 걸어봐요!";
        return new NotificationTemplate(destination + "까지 걸어가기 완료!", content);
    }

    private NotificationTemplate weeklyChallengeCompleted(Map<String, Object> payload) {
        return new NotificationTemplate(
            "이번 주 챌린지 완료!",
            NotificationPayload.requireString(payload, "groupName") + " 그룹에서 챌린지 1개를 완료했어요!"
        );
    }

    private String nickname(Map<String, Object> payload) {
        return NotificationPayload.requireString(payload, "nickname");
    }
}
