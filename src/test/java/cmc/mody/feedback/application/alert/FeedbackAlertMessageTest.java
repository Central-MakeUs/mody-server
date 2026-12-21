package cmc.mody.feedback.application.alert;

import static org.assertj.core.api.Assertions.assertThat;

import cmc.mody.feedback.application.event.FeedbackSubmittedEvent;
import cmc.mody.feedback.domain.FeedbackType;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FeedbackAlertMessageTest {
    private static final FeedbackSubmittedEvent BUG_EVENT =
        new FeedbackSubmittedEvent(10L, 20L, FeedbackType.BUG, "알림이 <두 번> 와요 & 늦어요\n둘째 줄");

    @Test
    @DisplayName("운영 오류 의견은 빨간 사이드바, 사이렌 헤더, 이스케이프된 본문, 콘솔 버튼을 담는다.")
    @SuppressWarnings("unchecked")
    void buildsProdBugCard() {
        Map<String, Object> payload = FeedbackAlertMessage.build(
            BUG_EVENT, "모<나>", new FeedbackAlertMessage.Options("prod", "https://console.example.com/", "iOS 1.2.2"));

        assertThat(payload.get("text"))
            .isEqualTo("<!channel> [prod] 새 고객 의견 (오류가 발생했어요) · 모<나> (iOS 1.2.2)");
        List<Map<String, Object>> attachments = (List<Map<String, Object>>) payload.get("attachments");
        assertThat(attachments).hasSize(1);
        assertThat(attachments.get(0).get("color")).isEqualTo(FeedbackAlertMessage.COLOR_BUG);

        List<Map<String, Object>> blocks = (List<Map<String, Object>>) attachments.get(0).get("blocks");
        assertThat(blocks).hasSize(6);
        assertThat(((Map<String, Object>) blocks.get(0).get("text")).get("text"))
            .isEqualTo("🚨 새 고객 의견이 접수됐어요");
        assertThat(blocks.get(1).toString())
            .contains("오류가 발생했어요")
            .contains("모&lt;나&gt; (`20`)");
        assertThat(((Map<String, Object>) blocks.get(3).get("text")).get("text"))
            .isEqualTo("알림이 &lt;두 번&gt; 와요 &amp; 늦어요\n둘째 줄");
        assertThat(blocks.get(4).toString())
            .contains("<!channel> · 환경: `prod` · 플랫폼: `iOS 1.2.2` · 의견 ID: `#10`");
        assertThat(blocks.get(5).toString()).contains("https://console.example.com/admin/feedbacks");
    }

    @Test
    @DisplayName("운영 유형별 사이드바 색상을 구분하고 일반 유형은 말풍선 헤더를 쓴다.")
    @SuppressWarnings("unchecked")
    void mapsProdColorsByFeedbackType() {
        Map<FeedbackType, String> expected = Map.of(
            FeedbackType.BUG, FeedbackAlertMessage.COLOR_BUG,
            FeedbackType.FEATURE_REQUEST, FeedbackAlertMessage.COLOR_FEATURE_REQUEST,
            FeedbackType.IMPROVEMENT, FeedbackAlertMessage.COLOR_IMPROVEMENT,
            FeedbackType.OTHER, FeedbackAlertMessage.COLOR_OTHER
        );

        expected.forEach((type, color) -> {
            FeedbackSubmittedEvent event = new FeedbackSubmittedEvent(1L, 2L, type, "내용");
            Map<String, Object> payload = FeedbackAlertMessage.build(
                event, "민석", new FeedbackAlertMessage.Options("prod", ""));
            List<Map<String, Object>> attachments = (List<Map<String, Object>>) payload.get("attachments");
            assertThat(attachments.get(0).get("color")).isEqualTo(color);
            List<Map<String, Object>> blocks = (List<Map<String, Object>>) attachments.get(0).get("blocks");
            String header = (String) ((Map<String, Object>) blocks.get(0).get("text")).get("text");
            if (type == FeedbackType.BUG) {
                assertThat(header).startsWith("🚨");
            } else {
                assertThat(header).startsWith("💬");
            }
        });
    }

    @Test
    @DisplayName("닉네임이나 콘솔 주소가 없고 비운영 환경이면 대체 문구, 노란색, 테스트 헤더를 쓰고 버튼을 뺀다.")
    @SuppressWarnings("unchecked")
    void fallsBackWithoutNicknameOrConsole() {
        Map<String, Object> payload = FeedbackAlertMessage.build(
            BUG_EVENT, null, new FeedbackAlertMessage.Options("dev", ""));

        List<Map<String, Object>> attachments = (List<Map<String, Object>>) payload.get("attachments");
        assertThat(attachments.get(0).get("color")).isEqualTo(FeedbackAlertMessage.COLOR_NON_PROD);

        List<Map<String, Object>> blocks = (List<Map<String, Object>>) attachments.get(0).get("blocks");
        assertThat(blocks).hasSize(5);
        assertThat(((Map<String, Object>) blocks.get(0).get("text")).get("text"))
            .isEqualTo("🧪 [dev] 새 고객 의견이 접수됐어요");
        assertThat(blocks.get(1).toString()).contains("알 수 없음 (`20`)");
        assertThat(blocks.get(4).toString())
            .doesNotContain("<!channel>")
            .contains("플랫폼: `알 수 없음`");
        assertThat(payload.get("text")).isEqualTo("[dev] 새 고객 의견 (오류가 발생했어요) · 알 수 없음 (알 수 없음)");
    }
}
