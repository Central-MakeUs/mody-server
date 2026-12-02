package cmc.mody.record.application.dto;

import cmc.mody.record.domain.RecordComment;

public record CommentCreateResult(Long commentId, Long recordId) {
    public static CommentCreateResult from(RecordComment comment) {
        return new CommentCreateResult(comment.getId(), comment.getRecordId());
    }
}
