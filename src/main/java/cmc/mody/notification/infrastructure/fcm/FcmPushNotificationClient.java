package cmc.mody.notification.infrastructure.fcm;

import cmc.mody.notification.application.NotificationLinkResolver;
import cmc.mody.notification.application.NotificationPushProperties;
import cmc.mody.notification.application.PushNotificationClient;
import cmc.mody.notification.application.PushNotificationResult;
import cmc.mody.notification.domain.Notification;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.SendResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "fcm", name = "enabled", havingValue = "true")
public class FcmPushNotificationClient implements PushNotificationClient {
    private static final int FCM_MULTICAST_LIMIT = 500;

    @SuppressWarnings("unused")
    private final FirebaseInitializer firebaseInitializer;
    private final NotificationLinkResolver linkResolver;
    private final NotificationPushProperties pushProperties;

    public FcmPushNotificationClient(
        FirebaseInitializer firebaseInitializer,
        NotificationLinkResolver linkResolver,
        NotificationPushProperties pushProperties
    ) {
        this.firebaseInitializer = firebaseInitializer;
        this.linkResolver = linkResolver;
        this.pushProperties = pushProperties;
    }

    @Override
    public PushNotificationResult send(Notification notification, List<String> tokens) {
        List<String> invalidTokens = new ArrayList<>();
        for (int start = 0; start < tokens.size(); start += FCM_MULTICAST_LIMIT) {
            int end = Math.min(start + FCM_MULTICAST_LIMIT, tokens.size());
            invalidTokens.addAll(sendChunk(notification, tokens.subList(start, end)));
        }
        return new PushNotificationResult(invalidTokens);
    }

    private List<String> sendChunk(Notification notification, List<String> tokens) {
        try {
            List<SendResponse> responses = FirebaseMessaging.getInstance()
                .sendEachForMulticast(buildMessage(notification, tokens))
                .getResponses();
            return collectInvalidTokens(notification, tokens, responses);
        } catch (FirebaseMessagingException exception) {
            throw new IllegalStateException("FCM 발송에 실패했습니다.", exception);
        }
    }

    private MulticastMessage buildMessage(Notification notification, List<String> tokens) {
        return MulticastMessage.builder()
            .addAllTokens(tokens)
            .setNotification(com.google.firebase.messaging.Notification.builder()
                .setTitle(pushProperties.applyTitlePrefix(notification.getTitle()))
                .setBody(notification.getContent())
                .build())
            .putAllData(data(notification))
            .build();
    }

    /** 실패한 토큰은 모두 로그로 남기고, 앱 삭제·잘못된 토큰만 무효 토큰으로 돌려준다. */
    private List<String> collectInvalidTokens(
        Notification notification,
        List<String> tokens,
        List<SendResponse> responses
    ) {
        List<String> invalidTokens = new ArrayList<>();
        for (int index = 0; index < responses.size(); index++) {
            SendResponse response = responses.get(index);
            if (response.isSuccessful()) {
                continue;
            }
            FirebaseMessagingException exception = response.getException();
            if (isInvalidToken(exception)) {
                invalidTokens.add(tokens.get(index));
            }
            log.warn(
                "FCM token send failed. notificationId={}, tokenIndex={}, error={}",
                notification.getId(),
                index,
                exception == null ? null : exception.getMessage()
            );
        }
        return invalidTokens;
    }

    private boolean isInvalidToken(FirebaseMessagingException exception) {
        if (exception == null) {
            return false;
        }
        MessagingErrorCode errorCode = exception.getMessagingErrorCode();
        return errorCode == MessagingErrorCode.UNREGISTERED || errorCode == MessagingErrorCode.INVALID_ARGUMENT;
    }

    private Map<String, String> data(Notification notification) {
        Map<String, String> data = new LinkedHashMap<>();
        put(data, "notificationId", notification.getId());
        put(data, "type", notification.getNotificationType());
        put(data, "referenceType", notification.getReferenceType());
        put(data, "referenceId", notification.getReferenceId());
        put(data, "link", linkResolver.resolve(notification));
        put(data, "imageKey", notification.getImageKey());
        return data;
    }

    private void put(Map<String, String> data, String key, Object value) {
        if (value == null) {
            return;
        }
        String text = String.valueOf(value);
        if (StringUtils.hasText(text)) {
            data.put(key, text);
        }
    }
}
