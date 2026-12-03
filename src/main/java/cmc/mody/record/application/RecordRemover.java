package cmc.mody.record.application;

import cmc.mody.record.domain.ActivityRecord;
import cmc.mody.record.domain.ActivityRecordGroup;
import cmc.mody.record.domain.RecordComment;
import cmc.mody.record.infrastructure.repository.ActivityRecordGroupRepository;
import cmc.mody.record.infrastructure.repository.RecordCommentRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 기록 하나를 지울 때 함께 지워야 하는 것(댓글, 그룹 공유)을 한 곳에서 지운다.
 * 사용자 삭제와 관리자 삭제가 같이 쓴다. 알림 취소처럼 경로마다 다른 후속 처리는 호출하는 쪽이 한다.
 */
@Component
@RequiredArgsConstructor
public class RecordRemover {
    private final RecordCommentRepository recordCommentRepository;
    private final ActivityRecordGroupRepository activityRecordGroupRepository;

    public void removeWithCommentsAndShares(ActivityRecord record) {
        Long recordId = record.getId();
        recordCommentRepository.findByRecordIdInAndDeletedAtIsNull(List.of(recordId))
            .forEach(RecordComment::delete);
        activityRecordGroupRepository.findByRecordIdAndDeletedAtIsNull(recordId)
            .forEach(ActivityRecordGroup::delete);
        record.delete();
    }
}
