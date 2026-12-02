package cmc.mody.feedback.application.dto;

import cmc.mody.feedback.domain.FeedbackType;

public record FeedbackCreateCommand(FeedbackType feedbackType, String content) {
}
