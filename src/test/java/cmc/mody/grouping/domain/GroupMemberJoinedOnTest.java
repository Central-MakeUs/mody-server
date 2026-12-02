package cmc.mody.grouping.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GroupMemberJoinedOnTest {
    private static final LocalDate JOINED_ON = LocalDate.of(2026, 12, 1);

    @Test
    @DisplayName("참여한 날부터 그룹에 속한 것으로 보고, 참여 전날은 아니다.")
    void joinedDayIsIncluded() {
        GroupMember groupMember = new GroupMember(1L, 10L, 20L, JOINED_ON.atTime(23, 0));

        assertThat(groupMember.wasJoinedOn(JOINED_ON.minusDays(1))).isFalse();
        assertThat(groupMember.wasJoinedOn(JOINED_ON)).isTrue();
        assertThat(groupMember.wasJoinedOn(JOINED_ON.plusDays(30))).isTrue();
    }

    @Test
    @DisplayName("나간 날과 그 뒤로는 그룹에 속하지 않은 것으로 본다.")
    void leftDayIsExcluded() {
        GroupMember groupMember = new GroupMember(1L, 10L, 20L, JOINED_ON.atStartOfDay());
        groupMember.leave(LocalDateTime.of(2026, 12, 5, 9, 0));

        assertThat(groupMember.wasJoinedOn(LocalDate.of(2026, 12, 4))).isTrue();
        assertThat(groupMember.wasJoinedOn(LocalDate.of(2026, 12, 5))).isFalse();
        assertThat(groupMember.wasJoinedOn(LocalDate.of(2026, 12, 6))).isFalse();
    }
}
