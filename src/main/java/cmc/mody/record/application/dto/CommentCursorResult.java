package cmc.mody.record.application.dto;

import java.util.List;

public record CommentCursorResult(List<CommentResult> comments, Long nextCursor, boolean hasNext) {
    public static CommentCursorResult from(CursorPage<CommentResult> page) {
        return new CommentCursorResult(page.items(), page.nextCursor(), page.hasNext());
    }
}
