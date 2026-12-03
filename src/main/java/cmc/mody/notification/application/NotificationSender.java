package cmc.mody.notification.application;

import cmc.mody.notification.domain.MemberPushToken;
import cmc.mody.notification.domain.Notification;
import cmc.mody.notification.infrastructure.repository.MemberPushTokenRepository;
import cmc.mody.notification.infrastructure.repository.NotificationRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class NotificationSender {
    private final NotificationRepository notificationRepository;
    private final MemberPushTokenRepository memberPushTokenRepository;
    private final PushNotificationClient pushNotificationClient;
    private final NotificationFailureAlertService notificationFailureAlertService;
    private final PushTokenInvalidationAlertService pushTokenInvalidationAlertService;

    public NotificationSender(
        NotificationRepository notificationRepository,
        MemberPushTokenRepository memberPushTokenRepository,
        PushNotificationClient pushNotificationClient,
        NotificationFailureAlertService notificationFailureAlertService,
        PushTokenInvalidationAlertService pushTokenInvalidationAlertService
    ) {
        this.notificationRepository = notificationRepository;
        this.memberPushTokenRepository = memberPushTokenRepository;
        this.pushNotificationClient = pushNotificationClient;
        this.notificationFailureAlertService = notificationFailureAlertService;
        this.pushTokenInvalidationAlertService = pushTokenInvalidationAlertService;
    }

    @Async("notificationExecutor")
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void sendAsync(Long notificationId) {
        send(notificationId);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void send(Long notificationId) {
        findProcessingNotification(notificationId).ifPresent(this::deliver);
    }

    private Optional<Notification> findProcessingNotification(Long notificationId) {
        return notificationRepository.findByIdAndDeletedAtIsNull(notificationId)
            .filter(Notification::isProcessing);
    }

    private void deliver(Notification notification) {
        try {
            List<String> tokens = findActiveTokens(notification.getReceiverMemberId());
            int invalidTokenCount = pushToTokens(notification, tokens);
            notification.markSent(LocalDateTime.now());
            log.info("notification sent notificationId={} type={} receiverId={} tokens={} invalidTokens={}",
                notification.getId(), notification.getNotificationType(), notification.getReceiverMemberId(),
                tokens.size(), invalidTokenCount);
        } catch (RuntimeException exception) {
            handleFailure(notification, exception);
        }
    }

    private List<String> findActiveTokens(Long memberId) {
        return memberPushTokenRepository.findByMemberIdAndEnabledTrueAndDeletedAtIsNull(memberId)
            .stream()
            .map(MemberPushToken::getFcmToken)
            .distinct()
            .toList();
    }

    /** 토큰이 있으면 푸시를 보내고 무효 토큰을 끈다. 무효 토큰 수를 돌려준다. */
    private int pushToTokens(Notification notification, List<String> tokens) {
        if (tokens.isEmpty()) {
            return 0;
        }
        PushNotificationResult result = pushNotificationClient.send(notification, tokens);
        disableInvalidTokens(result);
        return result.invalidTokens().size();
    }

    private void disableInvalidTokens(PushNotificationResult result) {
        if (!result.hasInvalidTokens()) {
            return;
        }
        List<MemberPushToken> invalidTokens =
            memberPushTokenRepository.findByFcmTokenInAndDeletedAtIsNull(result.invalidTokens());
        invalidTokens.forEach(MemberPushToken::disable);
        pushTokenInvalidationAlertService.record(invalidTokens);
    }

    private void handleFailure(Notification notification, RuntimeException exception) {
        notification.failDelivery(exception.getMessage(), LocalDateTime.now());
        if (notification.isDeliveryFailed()) {
            notificationFailureAlertService.notifyPermanentFailure(notification, exception);
            log.warn("Notification push failed permanently. notificationId={}", notification.getId(), exception);
            return;
        }
        log.warn(
            "Notification push failed. notificationId={}, retryCount={}, nextRetryAt={}",
            notification.getId(),
            notification.getRetryCount(),
            notification.getNextRetryAt(),
            exception
        );
    }
}
