package cmc.mody.feedback.application;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.id.IdGenerator;
import cmc.mody.feedback.application.dto.FeedbackCreateCommand;
import cmc.mody.feedback.application.dto.FeedbackCreateResult;
import cmc.mody.feedback.application.event.FeedbackSubmittedEvent;
import cmc.mody.feedback.domain.Feedback;
import cmc.mody.feedback.infrastructure.repository.FeedbackRepository;
import cmc.mody.member.domain.Member;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class FeedbackService {
    private final FeedbackRepository feedbackRepository;
    private final MemberRepository memberRepository;
    private final IdGenerator idGenerator;
    private final ApplicationEventPublisher events;

    @Transactional
    public FeedbackCreateResult createFeedback(Long memberId, FeedbackCreateCommand command) {
        getMember(memberId);
        Feedback feedback = feedbackRepository.save(
            Feedback.create(idGenerator.nextId(), memberId, command.feedbackType(), command.content())
        );
        log.info("feedback created feedbackId={} type={} length={}",
            feedback.getId(), feedback.getFeedbackType(), feedback.getContent().length());
        events.publishEvent(new FeedbackSubmittedEvent(
            feedback.getId(), memberId, feedback.getFeedbackType(), feedback.getContent(), command.userAgent()
        ));
        return new FeedbackCreateResult(feedback.getId());
    }

    private Member getMember(Long memberId) {
        return memberRepository.findById(memberId)
            .filter(Member::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }
}
