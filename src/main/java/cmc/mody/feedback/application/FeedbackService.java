package cmc.mody.feedback.application;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.id.IdGenerator;
import cmc.mody.feedback.domain.Feedback;
import cmc.mody.feedback.domain.FeedbackType;
import cmc.mody.feedback.infrastructure.repository.FeedbackRepository;
import cmc.mody.member.domain.Member;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class FeedbackService {
    private final FeedbackRepository feedbackRepository;
    private final MemberRepository memberRepository;
    private final IdGenerator idGenerator;

    @Transactional
    public FeedbackCreateResult createFeedback(Long memberId, FeedbackCreateCommand command) {
        memberRepository.findById(memberId)
            .filter(Member::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        String content = command.content() == null ? "" : command.content().strip();
        if (command.feedbackType() == null || content.isEmpty() || content.length() > Feedback.CONTENT_MAX_LENGTH) {
            throw new GeneralException(ErrorStatus.MYPAGE_FEEDBACK_INVALID);
        }
        Feedback feedback = feedbackRepository.save(
            new Feedback(idGenerator.nextId(), memberId, command.feedbackType(), content)
        );
        log.info("feedback created feedbackId={} type={} length={}",
            feedback.getId(), feedback.getFeedbackType(), content.length());
        return new FeedbackCreateResult(feedback.getId());
    }

    public record FeedbackCreateCommand(FeedbackType feedbackType, String content) {
    }

    public record FeedbackCreateResult(Long feedbackId) {
    }
}
