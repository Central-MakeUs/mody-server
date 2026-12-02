package cmc.mody.notice.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cmc.mody.admin.application.AdminNoticeService;
import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.member.domain.Member;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import cmc.mody.notice.application.dto.NoticeDetailResult;
import cmc.mody.notice.application.dto.NoticeListResult;
import cmc.mody.notice.application.dto.NoticeSummaryResult;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class NoticeServiceTest {
    private static final long MEMBER_ID = 9_830_001L;

    @Autowired private NoticeService noticeService;
    @Autowired private AdminNoticeService adminNoticeService;
    @Autowired private MemberRepository memberRepository;

    @BeforeEach
    void setUp() {
        memberRepository.save(new Member(MEMBER_ID, "회원", LocalDate.of(2000, 1, 1), BigDecimal.valueOf(60)));
    }

    @Test
    @DisplayName("공지사항은 삭제된 글을 빼고 최신순으로 커서 페이지를 나눠 보여준다.")
    void getNoticesNewestFirst() {
        AdminNoticeService.Item first = adminNoticeService.create("첫 공지", "내용1", "admin@mody");
        AdminNoticeService.Item second = adminNoticeService.create("둘째 공지", "내용2", "admin@mody");
        AdminNoticeService.Item third = adminNoticeService.create("셋째 공지", "내용3", "admin@mody");
        AdminNoticeService.Item deleted = adminNoticeService.create("지운 공지", "내용4", "admin@mody");
        adminNoticeService.delete(Long.parseLong(deleted.id()), "admin@mody");

        NoticeListResult page = noticeService.getNotices(MEMBER_ID, null, 2);
        assertThat(page.notices()).extracting(NoticeSummaryResult::title)
            .containsExactly("셋째 공지", "둘째 공지");
        assertThat(page.hasNext()).isTrue();
        assertThat(page.nextCursor()).isEqualTo(Long.parseLong(second.id()));

        NoticeListResult next = noticeService.getNotices(MEMBER_ID, page.nextCursor(), 2);
        assertThat(next.notices()).extracting(NoticeSummaryResult::noticeId)
            .containsExactly(Long.parseLong(first.id()));
        assertThat(next.hasNext()).isFalse();
        assertThat(next.nextCursor()).isNull();
        assertThat(third.publishedAt()).isNotNull();
    }

    @Test
    @DisplayName("공지사항 상세는 본문을 줄바꿈 그대로 돌려주고, 수정하면 바뀐 내용이 보인다.")
    void getNoticeDetail() {
        AdminNoticeService.Item created = adminNoticeService.create(" 약관 안내 ", "안녕하세요.\n모디 팀입니다.", "admin@mody");
        adminNoticeService.update(Long.parseLong(created.id()), "약관 개정 안내", "바뀐 내용\n둘째 줄", "editor@mody");

        NoticeDetailResult detail = noticeService.getNotice(MEMBER_ID, Long.parseLong(created.id()));

        assertThat(detail.title()).isEqualTo("약관 개정 안내");
        assertThat(detail.content()).isEqualTo("바뀐 내용\n둘째 줄");
        assertThat(detail.publishedAt()).isEqualTo(created.publishedAt());
    }

    @Test
    @DisplayName("삭제했거나 없는 공지사항은 NOTICE302로 거절한다.")
    void getDeletedNotice() {
        AdminNoticeService.Item created = adminNoticeService.create("지울 공지", "내용", "admin@mody");
        adminNoticeService.delete(Long.parseLong(created.id()), "admin@mody");

        assertThatThrownBy(() -> noticeService.getNotice(MEMBER_ID, Long.parseLong(created.id())))
            .isInstanceOfSatisfying(GeneralException.class,
                e -> assertThat(e.getStatus()).isEqualTo(ErrorStatus.NOTICE_NOT_FOUND));
    }

    @Test
    @DisplayName("관리자 공지사항은 제목과 내용이 비었거나 너무 길면 ADMIN303으로 거절한다.")
    void rejectInvalidNotice() {
        assertThatThrownBy(() -> adminNoticeService.create("  ", "내용", "admin@mody"))
            .isInstanceOfSatisfying(GeneralException.class,
                e -> assertThat(e.getStatus()).isEqualTo(ErrorStatus.ADMIN_NOTICE_INVALID));
        assertThatThrownBy(() -> adminNoticeService.create("제목", "가".repeat(5001), "admin@mody"))
            .isInstanceOfSatisfying(GeneralException.class,
                e -> assertThat(e.getStatus()).isEqualTo(ErrorStatus.ADMIN_NOTICE_INVALID));
    }
}
