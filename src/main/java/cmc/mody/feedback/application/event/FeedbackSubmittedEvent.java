package cmc.mody.feedback.application.event;

import cmc.mody.feedback.domain.FeedbackType;

/**
 * 새 의견이 저장됐다. 커밋된 뒤 Slack 알림에 쓰인다.
 *
 * @param feedbackId   저장된 의견 ID
 * @param memberId     보낸 회원 ID
 * @param feedbackType 의견 유형
 * @param content      앞뒤 공백을 지운 의견 내용
 * @param userAgent    요청 User-Agent 헤더 (플랫폼·앱 버전 판별용, 없으면 null)
 */
public record FeedbackSubmittedEvent(
    Long feedbackId,
    Long memberId,
    FeedbackType feedbackType,
    String content,
    String userAgent
) {
    public FeedbackSubmittedEvent(Long feedbackId, Long memberId, FeedbackType feedbackType, String content) {
        this(feedbackId, memberId, feedbackType, content, null);
    }
}
