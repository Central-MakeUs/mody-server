package cmc.mody.grouping.domain;

import static org.assertj.core.api.Assertions.assertThat;

import cmc.mody.member.domain.Member;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GroupMemberTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 2, 10, 0);

    @Test
    @DisplayName("참여하면 회원 닉네임을 그룹 표시 닉네임으로 복사하고 참여 상태가 된다.")
    void join() {
        Member member = member("모디");

        GroupMember groupMember = GroupMember.join(10L, member, 20L, NOW);

        assertThat(groupMember.getMemberId()).isEqualTo(1L);
        assertThat(groupMember.getGroupId()).isEqualTo(20L);
        assertThat(groupMember.getDisplayNickname()).isEqualTo("모디");
        assertThat(groupMember.getJoinedAt()).isEqualTo(NOW);
        assertThat(groupMember.getGroupMemberStatus()).isEqualTo(GroupMemberStatus.JOINED);
    }

    @Test
    @DisplayName("나가면 나간 상태와 시각을 남기고 삭제 처리된다.")
    void leave() {
        GroupMember groupMember = GroupMember.join(10L, member("모디"), 20L, NOW);

        groupMember.leave(NOW.plusDays(1));

        assertThat(groupMember.getGroupMemberStatus()).isEqualTo(GroupMemberStatus.LEFT);
        assertThat(groupMember.getLeftAt()).isEqualTo(NOW.plusDays(1));
        assertThat(groupMember.getDeletedAt()).isNotNull();
    }

    private Member member(String nickname) {
        return new Member(1L, nickname, LocalDate.of(2000, 1, 1), BigDecimal.valueOf(60));
    }
}
