package cmc.mody.record.domain;

import cmc.mody.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(
        name = "record_comment",
        indexes = {
                @Index(name = "idx_record_comment_record", columnList = "record_id"),
                @Index(name = "idx_record_comment_group_record", columnList = "group_id, record_id")
        }
)
public class RecordComment extends BaseEntity {
    @Column(name = "record_id", nullable = false)
    private Long recordId;

    @Column(name = "group_id", nullable = false)
    private Long groupId;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(nullable = false, length = 500)
    private String content;

    @Column(name = "emoji_id", length = 20)
    private String emojiId;

    public RecordComment(Long id, Long recordId, Long groupId, Long memberId, String content) {
        this(id, recordId, groupId, memberId, content, null);
    }

    public RecordComment(Long id, Long recordId, Long groupId, Long memberId, String content, String emojiId) {
        super(id);
        this.recordId = recordId;
        this.groupId = groupId;
        this.memberId = memberId;
        this.content = content;
        this.emojiId = emojiId;
    }

    /**
     * 입력한 댓글을 앞뒤 공백 없이 저장한다. 지원하는 이모지 토큰 하나뿐이면 이모지 댓글로 저장하고 content는 비운다.
     */
    public static RecordComment write(Long id, Long recordId, Long groupId, Long memberId, String rawContent) {
        String content = rawContent.trim();
        return CommentEmoji.findSingleEmojiId(content)
            .map(emojiId -> new RecordComment(id, recordId, groupId, memberId, "", emojiId))
            .orElseGet(() -> new RecordComment(id, recordId, groupId, memberId, content, null));
    }

    public boolean isWrittenBy(Long memberId) {
        return this.memberId.equals(memberId);
    }

    public boolean isOn(Long recordId, Long groupId) {
        return this.recordId.equals(recordId) && this.groupId.equals(groupId);
    }
}
