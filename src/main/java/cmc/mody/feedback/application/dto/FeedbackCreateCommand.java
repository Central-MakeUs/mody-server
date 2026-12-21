package cmc.mody.feedback.application.dto;

import cmc.mody.feedback.domain.FeedbackType;

public record FeedbackCreateCommand(FeedbackType feedbackType, String content, String userAgent) {
    public FeedbackCreateCommand(FeedbackType feedbackType, String content) {
        this(feedbackType, content, null);
    }
}
