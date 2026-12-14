package cmc.mody.feedback.application.alert;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;

import cmc.mody.common.alert.ServerErrorAlertSender;
import cmc.mody.feedback.application.event.FeedbackSubmittedEvent;
import cmc.mody.feedback.domain.FeedbackType;
import org.junit.jupiter.api.Test;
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

        then(sender).should(never()).send(any(), any());
    }

    @Test
    void committedFeedbackIsAlerted() {
        transactions.executeWithoutResult(status -> events.publishEvent(EVENT));

        then(sender).should().send(eq(WEBHOOK), contains("> 사진을 크게 보고 싶어요"));
    }

    @Test
    void alertFailureDoesNotFailFeedbackTransaction() {
        willThrow(new IllegalStateException("slack down")).given(sender).send(anyString(), anyString());

        assertThatCode(() -> transactions.executeWithoutResult(status -> events.publishEvent(EVENT)))
            .doesNotThrowAnyException();
    }
}
