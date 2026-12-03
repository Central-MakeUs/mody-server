package cmc.mody.report.application.dto;

import cmc.mody.report.domain.RecordReport;

public record RecordReportResult(Long reportId, Long recordId) {
    public static RecordReportResult from(RecordReport report) {
        return new RecordReportResult(report.getId(), report.getRecordId());
    }
}
