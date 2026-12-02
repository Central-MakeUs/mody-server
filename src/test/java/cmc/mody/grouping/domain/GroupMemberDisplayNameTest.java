package cmc.mody.grouping.domain;

import static org.assertj.core.api.Assertions.assertThat;

import cmc.mody.member.domain.Member;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GroupMemberDisplayNameTest {
    private final Member member = new Member(1L, "회원닉", LocalDate.of(2000, 1, 1), BigDecimal.valueOf(60));

    @Test
    @DisplayName("그룹 닉네임이 있으면 그룹 닉네임을 쓴다.")
    void groupNickname() {
        GroupMember groupMember = new GroupMember(10L, 1L, 100L, "그룹닉", null, LocalDateTime.now());

        assertThat(groupMember.displayName(member)).isEqualTo("그룹닉");
    }

    @Test
    @DisplayName("그룹 닉네임이 없으면 회원 닉네임을 쓴다.")
    void fallbackToMemberNickname() {
        GroupMember groupMember = new GroupMember(10L, 1L, 100L, LocalDateTime.now());

        assertThat(groupMember.displayName(member)).isEqualTo("회원닉");
    }
}
