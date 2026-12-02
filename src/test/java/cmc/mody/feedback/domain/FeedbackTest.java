package cmc.mody.feedback.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FeedbackTest {
    @Test
    @DisplayName("의견 내용은 앞뒤 공백을 지워 만든다.")
    void create() {
        Feedback feedback = Feedback.create(1L, 10L, FeedbackType.BUG, "  알림이 두 번 와요  ");

        assertThat(feedback.getContent()).isEqualTo("알림이 두 번 와요");
        assertThat(feedback.getFeedbackType()).isEqualTo(FeedbackType.BUG);
    }

    @Test
    @DisplayName("1000자는 허용한다.")
    void allowMaxLength() {
        Feedback feedback = Feedback.create(1L, 10L, FeedbackType.OTHER, "가".repeat(Feedback.CONTENT_MAX_LENGTH));

        assertThat(feedback.getContent()).hasSize(Feedback.CONTENT_MAX_LENGTH);
    }

    @Test
    @DisplayName("유형이 없거나 내용이 없거나 비었거나 1000자를 넘으면 MYPAGE_FEEDBACK_INVALID로 거절한다.")
    void rejectInvalid() {
        assertInvalid(null, "내용");
        assertInvalid(FeedbackType.OTHER, null);
        assertInvalid(FeedbackType.OTHER, "   ");
        assertInvalid(FeedbackType.OTHER, "가".repeat(Feedback.CONTENT_MAX_LENGTH + 1));
    }

    private void assertInvalid(FeedbackType feedbackType, String content) {
        assertThatThrownBy(() -> Feedback.create(1L, 10L, feedbackType, content))
            .isInstanceOfSatisfying(GeneralException.class,
                e -> assertThat(e.getStatus()).isEqualTo(ErrorStatus.MYPAGE_FEEDBACK_INVALID));
    }
}
