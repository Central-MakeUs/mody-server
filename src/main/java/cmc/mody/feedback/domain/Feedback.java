package cmc.mody.feedback.domain;

import cmc.mody.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "feedback", indexes = @Index(name = "idx_feedback_member", columnList = "member_id"))
public class Feedback extends BaseEntity {
    public static final int CONTENT_MAX_LENGTH = 1000;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(name = "feedback_type", nullable = false, length = 30)
    private FeedbackType feedbackType;

    @Column(name = "content", nullable = false, length = CONTENT_MAX_LENGTH)
    private String content;

    public Feedback(Long id, Long memberId, FeedbackType feedbackType, String content) {
        super(id);
        this.memberId = memberId;
        this.feedbackType = feedbackType;
        this.content = content;
    }
}
