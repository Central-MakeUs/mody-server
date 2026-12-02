package cmc.mody.record.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import cmc.mody.record.domain.ActivityRecord;
import cmc.mody.record.domain.ActivityRecordGroup;
import cmc.mody.record.domain.RecordComment;
import cmc.mody.record.infrastructure.repository.ActivityRecordGroupRepository;
import cmc.mody.record.infrastructure.repository.RecordCommentRepository;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RecordRemoverTest {
    private static final LocalDateTime AT = LocalDateTime.of(2026, 12, 1, 12, 0);

    @Mock
    private RecordCommentRepository recordCommentRepository;

    @Mock
    private ActivityRecordGroupRepository activityRecordGroupRepository;

    @Test
    @DisplayName("기록을 지우면 댓글과 모든 그룹 공유도 함께 지운다.")
    void removeWithCommentsAndShares() {
        ActivityRecord record = ActivityRecord.meal(20L, 30L, null, LocalTime.NOON, "샐러드", "records/20.jpg", AT);
        RecordComment comment = new RecordComment(1L, 20L, 10L, 31L, "좋아요");
        ActivityRecordGroup firstShare = new ActivityRecordGroup(2L, 20L, 10L, 30L, AT);
        ActivityRecordGroup secondShare = new ActivityRecordGroup(3L, 20L, 11L, 30L, AT);
        given(recordCommentRepository.findByRecordIdInAndDeletedAtIsNull(List.of(20L))).willReturn(List.of(comment));
        given(activityRecordGroupRepository.findByRecordIdAndDeletedAtIsNull(20L))
            .willReturn(List.of(firstShare, secondShare));

        new RecordRemover(recordCommentRepository, activityRecordGroupRepository).removeWithCommentsAndShares(record);

        assertThat(record.isActive()).isFalse();
        assertThat(comment.isActive()).isFalse();
        assertThat(firstShare.isActive()).isFalse();
        assertThat(secondShare.isActive()).isFalse();
    }
}
