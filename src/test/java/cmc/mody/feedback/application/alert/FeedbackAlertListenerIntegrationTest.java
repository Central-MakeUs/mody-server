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
    private static final FeedbackSubmittedEvent EVENT =
        new FeedbackSubmittedEvent(9_850_001L, 9_850_002L, FeedbackType.IMPROVEMENT, "사진을 크게 보고 싶어요");

    @Autowired private TransactionTemplate transactions;
    @Autowired private ApplicationEventPublisher events;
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
        assertThat(captor.getValue().toString()).contains("사진을 크게 보고 싶어요");
    }

    @Test
    void alertFailureDoesNotFailFeedbackTransaction() {
        willThrow(new IllegalStateException("slack down")).given(sender).sendPayload(anyString(), anyMap());

        assertThatCode(() -> transactions.executeWithoutResult(status -> events.publishEvent(EVENT)))
            .doesNotThrowAnyException();
    }
}
