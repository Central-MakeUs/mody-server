package cmc.mody.feedback.application.alert;

import static org.assertj.core.api.Assertions.assertThat;

import cmc.mody.feedback.application.event.FeedbackSubmittedEvent;
import cmc.mody.feedback.domain.FeedbackType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FeedbackAlertMessageTest {
    private static final FeedbackSubmittedEvent EVENT =
        new FeedbackSubmittedEvent(10L, 20L, FeedbackType.BUG, "알림이 <두 번> 와요 & 늦어요\n둘째 줄");

    @Test
    @DisplayName("유형 문구, 보낸 사람, 인용된 내용, 콘솔 링크를 담고 회원 입력은 이스케이프한다.")
    void buildsMessage() {
        String message = FeedbackAlertMessage.build(EVENT, "모<나>",
            new FeedbackAlertMessage.Options("prod", "https://console.example.com/"));

        assertThat(message)
            .startsWith(":speech_balloon: *[prod] 새 의견이 접수됐어요*")
            .contains("*유형*: 오류가 발생했어요")
            .contains("*보낸 사람*: 모&lt;나&gt; (`20`)")
            .contains("> 알림이 &lt;두 번&gt; 와요 &amp; 늦어요\n> 둘째 줄")
            .contains("의견 ID `10` · <https://console.example.com/admin/feedbacks|콘솔 의견함>");
    }

    @Test
    @DisplayName("닉네임을 찾지 못하거나 콘솔 주소가 없으면 대체 문구를 쓰고 링크를 뺀다.")
    void fallsBackWithoutNicknameOrConsole() {
        String message = FeedbackAlertMessage.build(EVENT, null, new FeedbackAlertMessage.Options("dev", ""));

        assertThat(message)
            .startsWith(":test_tube: *[dev] 새 의견이 접수됐어요*")
            .contains("*보낸 사람*: 알 수 없음 (`20`)")
            .endsWith("의견 ID `10`");
    }
}
