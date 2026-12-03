package cmc.mody.notice.application;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.member.domain.Member;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import cmc.mody.notice.application.dto.NoticeDetailResult;
import cmc.mody.notice.application.dto.NoticeListResult;
import cmc.mody.notice.domain.Notice;
import cmc.mody.notice.infrastructure.repository.NoticeRepository;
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
        List<Notice> fetched = findNoticesBefore(cursor, pageSize + 1);
        return NoticeListResult.of(fetched, pageSize);
    }

    public NoticeDetailResult getNotice(Long memberId, Long noticeId) {
        getMember(memberId);
        return NoticeDetailResult.from(getNotice(noticeId));
    }

    private int normalizeSize(Integer size) {
        if (size == null || size < 1) {
            return DEFAULT_SIZE;
        }
        return Math.min(size, MAX_SIZE);
    }

    /** 최신순으로 cursor보다 앞선 공지를 limit개까지 찾는다. cursor가 없으면 처음부터 찾는다. */
    private List<Notice> findNoticesBefore(Long cursor, int limit) {
        PageRequest page = PageRequest.of(0, limit);
        if (cursor == null) {
            return noticeRepository.findByDeletedAtIsNullOrderByIdDesc(page);
        }
        return noticeRepository.findByDeletedAtIsNullAndIdLessThanOrderByIdDesc(cursor, page);
    }

    private Notice getNotice(Long noticeId) {
        return noticeRepository.findByIdAndDeletedAtIsNull(noticeId)
            .orElseThrow(() -> new GeneralException(ErrorStatus.NOTICE_NOT_FOUND));
    }

    private Member getMember(Long memberId) {
        return memberRepository.findById(memberId)
            .filter(Member::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }
}
