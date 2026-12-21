package cmc.mody.feedback.application.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;

import cmc.mody.common.alert.ServerErrorAlertSender;
import cmc.mody.feedback.application.event.FeedbackSubmittedEvent;
import cmc.mody.feedback.domain.FeedbackType;
import cmc.mody.notification.domain.MemberPushToken;
import cmc.mody.notification.domain.PushPlatform;
import cmc.mody.notification.infrastructure.repository.MemberPushTokenRepository;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

/** 커밋 후에만 알리고, 알림 실패가 의견 저장 트랜잭션을 실패시키지 않는지 확인한다. */
@SpringBootTest(properties = {
    "feedback-alert.slack.enabled=true",
    "feedback-alert.slack.webhook-url=https://hooks.example.com/feedback"
})
class FeedbackAlertListenerIntegrationTest {
    private static final String WEBHOOK = "https://hooks.example.com/feedback";
    private static final FeedbackSubmittedEvent EVENT = new FeedbackSubmittedEvent(
        9_850_001L, 9_850_002L, FeedbackType.IMPROVEMENT, "사진을 크게 보고 싶어요",
        "Mody/1.2.2 (com.jagsim.mody; build:2; iOS 27.2.1) Alamofire/5.12.2"
    );

    @Autowired private TransactionTemplate transactions;
    @Autowired private ApplicationEventPublisher events;
    @Autowired private MemberPushTokenRepository memberPushTokenRepository;
    @MockitoBean private ServerErrorAlertSender sender;

    @Test
    void rolledBackFeedbackIsNotAlerted() {
        transactions.executeWithoutResult(status -> {
            events.publishEvent(EVENT);
            status.setRollbackOnly();
        });

        then(sender).should(never()).sendPayload(any(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void committedFeedbackIsAlerted() {
        transactions.executeWithoutResult(status -> events.publishEvent(EVENT));

        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        then(sender).should().sendPayload(eq(WEBHOOK), captor.capture());
        assertThat(captor.getValue().toString())
            .contains("사진을 크게 보고 싶어요")
            .contains("플랫폼: `iOS 1.2.2`");
    }

    @Test
    @SuppressWarnings("unchecked")
    void fallsBackToLatestEnabledPushTokenWhenUserAgentMissing() {
        long memberId = 9_850_099L;
        memberPushTokenRepository.save(new MemberPushToken(
            9_850_100L, memberId, "device-android", PushPlatform.ANDROID,
            "fcm-fallback-test-token", LocalDateTime.now()
        ));
        try {
            FeedbackSubmittedEvent eventWithoutUa = new FeedbackSubmittedEvent(
                9_850_101L, memberId, FeedbackType.BUG, "알림 설정 버그", null
            );

            transactions.executeWithoutResult(status -> events.publishEvent(eventWithoutUa));

            ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
            then(sender).should().sendPayload(eq(WEBHOOK), captor.capture());
            assertThat(captor.getValue().toString()).contains("플랫폼: `Android`");
        } finally {
            memberPushTokenRepository.deleteById(9_850_100L);
        }
    }

    @Test
    void alertFailureDoesNotFailFeedbackTransaction() {
        willThrow(new IllegalStateException("slack down")).given(sender).sendPayload(anyString(), anyMap());

        assertThatCode(() -> transactions.executeWithoutResult(status -> events.publishEvent(EVENT)))
            .doesNotThrowAnyException();
    }
}
