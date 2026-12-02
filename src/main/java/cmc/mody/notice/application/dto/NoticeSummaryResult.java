package cmc.mody.notice.application.dto;

import cmc.mody.notice.domain.Notice;
import java.time.LocalDateTime;

public record NoticeSummaryResult(Long noticeId, String title, LocalDateTime publishedAt) {
    public static NoticeSummaryResult from(Notice notice) {
        return new NoticeSummaryResult(notice.getId(), notice.getTitle(), notice.getCreatedAt());
    }
}
