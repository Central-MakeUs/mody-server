package cmc.mody.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NotificationTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 2, 10, 0);

    @Test
    @DisplayName("발송 실패 시 재시도가 남았으면 1분, 5분, 30분 뒤로 다시 대기시킨다.")
    void failDeliveryReschedulesWithBackoff() {
        Notification notification = notification(3);

        notification.failDelivery("fcm down", NOW);
        assertThat(notification.getDeliveryStatus()).isEqualTo(NotificationDeliveryStatus.PENDING);
        assertThat(notification.getRetryCount()).isEqualTo(1);
        assertThat(notification.getNextRetryAt()).isEqualTo(NOW.plusMinutes(1));

        notification.failDelivery("fcm down", NOW);
        assertThat(notification.getNextRetryAt()).isEqualTo(NOW.plusMinutes(5));

        notification.failDelivery("fcm down", NOW);
        assertThat(notification.getNextRetryAt()).isEqualTo(NOW.plusMinutes(30));
        assertThat(notification.isDeliveryFailed()).isFalse();
    }

    @Test
    @DisplayName("재시도 횟수를 다 쓰면 최종 실패로 둔다.")
    void failDeliveryMarksFailedWhenNoRetryLeft() {
        Notification notification = notification(0);

        notification.failDelivery("fcm down", NOW);

        assertThat(notification.isDeliveryFailed()).isTrue();
        assertThat(notification.getLastError()).isEqualTo("fcm down");
        assertThat(notification.getRetryCount()).isZero();
    }

    @Test
    @DisplayName("수신자 본인인지 묻고, 수신자가 없는 알림은 누구의 것도 아니다.")
    void isReceivedBy() {
        assertThat(notification(3).isReceivedBy(1L)).isTrue();
        assertThat(notification(3).isReceivedBy(2L)).isFalse();
        Notification broadcast = new Notification(
            2L, null, NotificationType.ADMIN_ANNOUNCEMENT, "공지", "내용", LocalDateTime.now()
        );
        assertThat(broadcast.isReceivedBy(1L)).isFalse();
    }

    @Test
    @DisplayName("발송 중으로 잡힌 알림만 발송 중이다.")
    void isProcessing() {
        Notification notification = notification(3);
        assertThat(notification.isProcessing()).isFalse();

        notification.markProcessing("worker-1", NOW);

        assertThat(notification.isProcessing()).isTrue();
    }

    private Notification notification(int maxRetry) {
        return new Notification(
            1L,
            1L,
            NotificationType.COMMENT_CREATED,
            "제목",
            "내용",
            null,
            "RECORD",
            10L,
            NOW,
            maxRetry,
            "COMMENT_CREATED:COMMENT:1:1"
        );
    }
}
