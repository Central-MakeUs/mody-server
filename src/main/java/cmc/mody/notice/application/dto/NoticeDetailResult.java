package cmc.mody.notice.application.dto;

import cmc.mody.notice.domain.Notice;
import java.time.LocalDateTime;

public record NoticeDetailResult(Long noticeId, String title, String content, LocalDateTime publishedAt) {
    public static NoticeDetailResult from(Notice notice) {
        return new NoticeDetailResult(notice.getId(), notice.getTitle(), notice.getContent(), notice.getCreatedAt());
    }
}
