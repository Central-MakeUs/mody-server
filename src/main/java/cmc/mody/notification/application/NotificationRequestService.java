package cmc.mody.notification.application;

import cmc.mody.notification.application.event.NotificationRequestedEvent;
import cmc.mody.notification.domain.NotificationType;
import cmc.mody.notification.infrastructure.repository.NotificationRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class NotificationRequestService {
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private static final List<NotificationType> BUDDY_RECORD_TYPES = List.of(
        NotificationType.BUDDY_MEAL_RECORDED,
        NotificationType.BUDDY_EXERCISE_RECORDED
    );

    private final ApplicationEventPublisher eventPublisher;
    private final NotificationBuddyRecordProperties buddyRecordProperties;
    private final NotificationRepository notificationRepository;
    private Clock clock = Clock.system(KST);

    public NotificationRequestService(
        ApplicationEventPublisher eventPublisher,
        NotificationBuddyRecordProperties buddyRecordProperties,
        NotificationRepository notificationRepository
    ) {
        this.eventPublisher = eventPublisher;
        this.buddyRecordProperties = buddyRecordProperties;
        this.notificationRepository = notificationRepository;
    }

    void useClock(Clock clock) {
        this.clock = clock;
    }

    public void request(NotificationRequestedEvent event) {
        eventPublisher.publishEvent(event);
    }

    /** groupId는 댓글이 작성된 그룹이다. 알림을 누르면 그 그룹의 기록 상세로 이동한다(#305). */
    public void requestCommentCreated(
        Long recordId,
        Long groupId,
        Long commentId,
        Long commenterMemberId,
        String nickname
    ) {
        request(NotificationRequestedEvent.immediate(
            NotificationType.COMMENT_CREATED,
            Map.of(
                "recordId", recordId,
                "groupId", groupId,
                "commentId", commentId,
                "commenterMemberId", commenterMemberId,
                "nickname", nickname
            ),
            "RECORD",
            recordId
        ));
    }

    public void requestGroupMemberJoined(Long groupId, String groupName, Long joinedMemberId, String nickname) {
        request(NotificationRequestedEvent.immediate(
            NotificationType.GROUP_MEMBER_JOINED,
            Map.of(
                "groupId", groupId,
                "groupName", groupName,
                "joinedMemberId", joinedMemberId,
                "nickname", nickname
            ),
            "GROUP",
            groupId
        ));
    }

    public void requestMealReminder(Long memberId, String mealType, String date) {
        request(NotificationRequestedEvent.immediate(
            NotificationType.MEAL_REMINDER,
            Map.of(
                "receiverMemberId", memberId,
                "mealType", mealType,
                "date", date
            ),
            "MEMBER",
            memberId
        ));
    }

    public void requestExerciseReminder(Long memberId, String scheduledTime, String date) {
        request(NotificationRequestedEvent.immediate(
            NotificationType.EXERCISE_REMINDER,
            Map.of(
                "receiverMemberId", memberId,
                "scheduledTime", scheduledTime,
                "date", date
            ),
            "MEMBER",
            memberId
        ));
    }

    public void requestGroupRecordStreakRisk(Long groupId, Long memberId, String nickname, String date) {
        request(NotificationRequestedEvent.immediate(
            NotificationType.GROUP_RECORD_STREAK_RISK,
            Map.of(
                "groupId", groupId,
                "receiverMemberId", memberId,
                "nickname", nickname,
                "date", date
            ),
            "GROUP",
            groupId
        ));
    }

    public void requestBuddyNudge(
        Long groupId,
        Long senderMemberId,
        String senderNickname,
        Long receiverMemberId,
        String date
    ) {
        request(NotificationRequestedEvent.immediate(
            NotificationType.BUDDY_NUDGE,
            Map.of(
                "groupId", groupId,
                "senderMemberId", senderMemberId,
                "nickname", senderNickname,
                "receiverMemberId", receiverMemberId,
                "date", date
            ),
            "GROUP",
            groupId
        ));
    }

    public void requestWeeklyChallengeCompleted(Long groupId, String groupName, Long groupChallengeId) {
        request(NotificationRequestedEvent.immediate(
            NotificationType.WEEKLY_CHALLENGE_COMPLETED,
            Map.of(
                "groupId", groupId,
                "groupName", groupName
            ),
            "CHALLENGE",
            groupChallengeId
        ));
    }

    public void requestStepChallengeCompleted(
        Long groupId,
        Long groupChallengeId,
        String destination,
        String nextDestination
    ) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("groupId", groupId);
        payload.put("destination", destination);
        if (nextDestination != null) {
            payload.put("nextDestination", nextDestination);
        }
        request(NotificationRequestedEvent.immediate(
            NotificationType.STEP_CHALLENGE_COMPLETED,
            payload,
            "CHALLENGE",
            groupChallengeId
        ));
    }

    public void requestBuddyRecordCreated(
        NotificationType type,
        Long groupId,
        Long recordId,
        Long writerMemberId,
        String nickname
    ) {
        if (isBuddyRecordNotificationMuted()) {
            return;
        }
        request(NotificationRequestedEvent.immediate(
            type,
            Map.of(
                "groupId", groupId,
                "recordId", recordId,
                "writerMemberId", writerMemberId,
                "nickname", nickname
            ),
            "RECORD",
            recordId
        ));
    }

    public void cancelBuddyRecordCreated(Long recordId) {
        notificationRepository.deleteByRecord(recordId, BUDDY_RECORD_TYPES, LocalDateTime.now(clock));
    }

    /** 버디 기록 알림이 꺼져 있거나 KST 방해 금지 시간이면 보내지 않는다. */
    private boolean isBuddyRecordNotificationMuted() {
        return !buddyRecordProperties.isEnabled()
            || buddyRecordProperties.isQuietTime(LocalTime.now(clock.withZone(KST)));
    }
}
