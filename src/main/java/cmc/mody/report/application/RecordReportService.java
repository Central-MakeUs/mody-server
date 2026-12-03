package cmc.mody.report.application;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.id.IdGenerator;
import cmc.mody.member.domain.Member;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import cmc.mody.record.domain.ActivityRecord;
import cmc.mody.report.application.dto.RecordReportResult;
import cmc.mody.report.application.event.ReportFiledEvent;
import cmc.mody.report.domain.RecordReport;
import cmc.mody.report.infrastructure.repository.RecordReportRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 기록 신고. 피드에서 보이는 기록만 신고할 수 있고, 같은 기록을 다시 신고하면 기존 신고를 돌려준다. */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecordReportService {
    private final IdGenerator idGenerator;
    private final MemberRepository memberRepository;
    private final ReportTargetValidator reportTargetValidator;
    private final RecordReportRepository recordReportRepository;
    private final ApplicationEventPublisher events;

    @Transactional
    public RecordReportResult reportRecord(Long memberId, Long groupId, Long recordId) {
        getMember(memberId);
        reportTargetValidator.validateGroupMembership(memberId, groupId);
        ActivityRecord record = reportTargetValidator.getVisibleRecord(groupId, recordId);
        return recordReportRepository
            .findByReporterMemberIdAndRecordIdAndDeletedAtIsNull(memberId, record.getId())
            .map(RecordReportResult::from)
            .orElseGet(() -> saveReport(memberId, record.getId()));
    }

    private RecordReportResult saveReport(Long memberId, Long recordId) {
        RecordReport savedReport =
            recordReportRepository.save(new RecordReport(idGenerator.nextId(), memberId, recordId));
        log.info("record reported reportId={} recordId={}", savedReport.getId(), recordId);
        events.publishEvent(ReportFiledEvent.record(recordId, savedReport.getId()));
        return RecordReportResult.from(savedReport);
    }

    private Member getMember(Long memberId) {
        return memberRepository.findById(memberId)
            .filter(Member::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }
}
