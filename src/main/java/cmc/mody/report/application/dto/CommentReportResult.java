package cmc.mody.report.application.dto;

import cmc.mody.report.domain.CommentReport;

public record CommentReportResult(Long reportId, Long commentId) {
    public static CommentReportResult from(CommentReport report) {
        return new CommentReportResult(report.getId(), report.getCommentId());
    }
}
