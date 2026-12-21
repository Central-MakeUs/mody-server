package cmc.mody.feedback.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cmc.mody.admin.application.AdminFeedbackService;
import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.feedback.application.dto.FeedbackCreateCommand;
import cmc.mody.feedback.application.dto.FeedbackCreateResult;
import cmc.mody.feedback.application.event.FeedbackSubmittedEvent;
import cmc.mody.feedback.domain.FeedbackType;
import cmc.mody.member.domain.Member;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
@RecordApplicationEvents
class FeedbackServiceTest {
    private static final long MEMBER_ID = 9_840_001L;
    private static final long WITHDRAWN_MEMBER_ID = 9_840_002L;

    @Autowired private FeedbackService feedbackService;
    @Autowired private AdminFeedbackService adminFeedbackService;
    @Autowired private MemberRepository memberRepository;
    @Autowired private EntityManager em;
    @Autowired private ApplicationEvents events;

    @BeforeEach
    void setUp() {
        memberRepository.save(new Member(MEMBER_ID, "모나", LocalDate.of(2000, 1, 1), BigDecimal.valueOf(60)));
        memberRepository.save(new Member(WITHDRAWN_MEMBER_ID, "떠난회원", LocalDate.of(2000, 1, 1), BigDecimal.valueOf(60)));
    }

    @Test
    @DisplayName("의견은 앞뒤 공백을 지워 저장하고, 관리 화면에서 최신순·유형별로 볼 수 있다.")
    void createAndListFeedback() {
        feedbackService.createFeedback(MEMBER_ID,
            new FeedbackCreateCommand(FeedbackType.IMPROVEMENT, "  사진을 크게 보고 싶어요  "));
        feedbackService.createFeedback(WITHDRAWN_MEMBER_ID,
            new FeedbackCreateCommand(FeedbackType.BUG, "알림이 두 번 와요"));
        memberRepository.findById(WITHDRAWN_MEMBER_ID).orElseThrow().delete();
        em.flush();

        AdminFeedbackService.Page all = adminFeedbackService.list(null, null, 30);
        assertThat(all.items()).extracting(AdminFeedbackService.Item::content)
            .containsExactly("알림이 두 번 와요", "사진을 크게 보고 싶어요");
        assertThat(all.items().get(0).memberWithdrawn()).isTrue();
        assertThat(all.items().get(1).nickname()).isEqualTo("모나");
        assertThat(all.items().get(1).memberWithdrawn()).isFalse();

        AdminFeedbackService.Page bugs = adminFeedbackService.list("BUG", null, 30);
        assertThat(bugs.items()).extracting(AdminFeedbackService.Item::feedbackType).containsExactly("BUG");

        AdminFeedbackService.Page firstPage = adminFeedbackService.list(null, null, 1);
        assertThat(firstPage.hasMore()).isTrue();
        AdminFeedbackService.Page secondPage = adminFeedbackService.list(null, firstPage.nextCursor(), 1);
        assertThat(secondPage.items()).extracting(AdminFeedbackService.Item::content)
            .containsExactly("사진을 크게 보고 싶어요");
        assertThat(secondPage.hasMore()).isFalse();
    }

    @Test
    @DisplayName("유형이 없거나 내용이 비었거나 1000자를 넘으면 MYPAGE304로 거절한다.")
    void rejectInvalidFeedback() {
        for (FeedbackCreateCommand command : new FeedbackCreateCommand[] {
            new FeedbackCreateCommand(null, "내용"),
            new FeedbackCreateCommand(FeedbackType.OTHER, "   "),
            new FeedbackCreateCommand(FeedbackType.OTHER, "가".repeat(1001))
        }) {
            assertThatThrownBy(() -> feedbackService.createFeedback(MEMBER_ID, command))
                .isInstanceOfSatisfying(GeneralException.class,
                    e -> assertThat(e.getStatus()).isEqualTo(ErrorStatus.MYPAGE_FEEDBACK_INVALID));
        }
    }

    @Test
    @DisplayName("의견을 저장하면 User-Agent를 포함한 Slack 알림용 접수 이벤트를 발행한다.")
    void publishSubmittedEvent() {
        String ua = "Mody/1.2.2 (com.jagsim.mody; build:2; iOS 27.2.1) Alamofire/5.12.2";
        FeedbackCreateResult result = feedbackService.createFeedback(MEMBER_ID,
            new FeedbackCreateCommand(FeedbackType.FEATURE_REQUEST, "  다크 모드가 있으면 좋겠어요 ", ua));

        assertThat(events.stream(FeedbackSubmittedEvent.class)).containsExactly(new FeedbackSubmittedEvent(
            result.feedbackId(), MEMBER_ID, FeedbackType.FEATURE_REQUEST, "다크 모드가 있으면 좋겠어요", ua
        ));
    }
}
