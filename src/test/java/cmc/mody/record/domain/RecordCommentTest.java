package cmc.mody.record.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RecordCommentTest {
    @Test
    @DisplayName("댓글은 앞뒤 공백을 지워 저장한다.")
    void writeTrimsContent() {
        RecordComment comment = RecordComment.write(1L, 100L, 10L, 5L, "  좋다  ");

        assertThat(comment.getContent()).isEqualTo("좋다");
        assertThat(comment.getEmojiId()).isNull();
    }

    @Test
    @DisplayName("이모지 토큰 하나뿐이면 이모지 댓글로 저장하고 내용은 비운다.")
    void writeEmojiOnly() {
        RecordComment comment = RecordComment.write(1L, 100L, 10L, 5L, " :mody-heart: ");

        assertThat(comment.getContent()).isEmpty();
        assertThat(comment.getEmojiId()).isEqualTo("heart");
    }

    @Test
    @DisplayName("텍스트 사이 이모지 토큰은 내용 그대로 둔다.")
    void writeInlineEmoji() {
        RecordComment comment = RecordComment.write(1L, 100L, 10L, 5L, "오늘도 :mody-fire: 화이팅");

        assertThat(comment.getContent()).isEqualTo("오늘도 :mody-fire: 화이팅");
        assertThat(comment.getEmojiId()).isNull();
    }

    @Test
    @DisplayName("작성자와 댓글이 달린 기록·그룹을 확인한다.")
    void ownershipAndTarget() {
        RecordComment comment = RecordComment.write(1L, 100L, 10L, 5L, "좋다");

        assertThat(comment.isWrittenBy(5L)).isTrue();
        assertThat(comment.isWrittenBy(6L)).isFalse();
        assertThat(comment.isOn(100L, 10L)).isTrue();
        assertThat(comment.isOn(100L, 11L)).isFalse();
        assertThat(comment.isOn(101L, 10L)).isFalse();
    }
}
