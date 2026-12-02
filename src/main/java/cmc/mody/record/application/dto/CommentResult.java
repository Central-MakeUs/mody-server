package cmc.mody.record.application.dto;

import java.time.LocalDateTime;

public record CommentResult(
    Long commentId,
    Long memberId,
    String nickname,
    String profileImageUrl,
    String content,
    String emojiId,
    LocalDateTime createdAt,
    boolean isMine
) {
}
