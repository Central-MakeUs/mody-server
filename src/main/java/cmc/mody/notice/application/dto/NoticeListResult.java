package cmc.mody.notice.application.dto;

import cmc.mody.notice.domain.Notice;
import java.util.List;

public record NoticeListResult(List<NoticeSummaryResult> notices, Long nextCursor, boolean hasNext) {
    /** pageSize보다 하나 더 조회한 목록을 받아 다음 페이지 여부와 커서를 정한다. */
    public static NoticeListResult of(List<Notice> fetched, int pageSize) {
        boolean hasNext = fetched.size() > pageSize;
        List<Notice> page = hasNext ? fetched.subList(0, pageSize) : fetched;
        Long nextCursor = hasNext ? page.get(page.size() - 1).getId() : null;
        return new NoticeListResult(
            page.stream().map(NoticeSummaryResult::from).toList(),
            nextCursor,
            hasNext
        );
    }
}
