package cmc.mody.notice.application;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.member.domain.Member;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import cmc.mody.notice.domain.Notice;
import cmc.mody.notice.infrastructure.repository.NoticeRepository;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NoticeService {
    static final int DEFAULT_SIZE = 20;
    static final int MAX_SIZE = 50;

    private final NoticeRepository noticeRepository;
    private final MemberRepository memberRepository;

    public NoticeListResult getNotices(Long memberId, Long cursor, Integer size) {
        getMember(memberId);
        int pageSize = normalizeSize(size);
        PageRequest page = PageRequest.of(0, pageSize + 1);
        List<Notice> notices = cursor == null
            ? noticeRepository.findByDeletedAtIsNullOrderByIdDesc(page)
            : noticeRepository.findByDeletedAtIsNullAndIdLessThanOrderByIdDesc(cursor, page);
        boolean hasNext = notices.size() > pageSize;
        List<Notice> pageNotices = hasNext ? notices.subList(0, pageSize) : notices;
        Long nextCursor = hasNext ? pageNotices.get(pageNotices.size() - 1).getId() : null;
        return new NoticeListResult(
            pageNotices.stream()
                .map(notice -> new NoticeSummaryResult(notice.getId(), notice.getTitle(), notice.getCreatedAt()))
                .toList(),
            nextCursor,
            hasNext
        );
    }

    public NoticeDetailResult getNotice(Long memberId, Long noticeId) {
        getMember(memberId);
        Notice notice = noticeRepository.findByIdAndDeletedAtIsNull(noticeId)
            .orElseThrow(() -> new GeneralException(ErrorStatus.NOTICE_NOT_FOUND));
        return new NoticeDetailResult(notice.getId(), notice.getTitle(), notice.getContent(), notice.getCreatedAt());
    }

    private int normalizeSize(Integer size) {
        if (size == null || size < 1) {
            return DEFAULT_SIZE;
        }
        return Math.min(size, MAX_SIZE);
    }

    private Member getMember(Long memberId) {
        return memberRepository.findById(memberId)
            .filter(Member::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    public record NoticeListResult(List<NoticeSummaryResult> notices, Long nextCursor, boolean hasNext) {
    }

    public record NoticeSummaryResult(Long noticeId, String title, LocalDateTime publishedAt) {
    }

    public record NoticeDetailResult(Long noticeId, String title, String content, LocalDateTime publishedAt) {
    }
}
