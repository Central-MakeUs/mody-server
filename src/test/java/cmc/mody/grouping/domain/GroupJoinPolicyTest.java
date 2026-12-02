package cmc.mody.grouping.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GroupJoinPolicyTest {
    @Test
    @DisplayName("회원은 3개 그룹까지 참여 중이면 하나 더 참여할 수 있고, 4개면 더 참여할 수 없다.")
    void validateJoinableGroupCount() {
        assertThatCode(() -> GroupJoinPolicy.validateJoinableGroupCount(3)).doesNotThrowAnyException();
        assertThatThrownBy(() -> GroupJoinPolicy.validateJoinableGroupCount(4))
            .isInstanceOf(GeneralException.class)
            .extracting("status")
            .isEqualTo(ErrorStatus.GROUP_LIMIT_EXCEEDED);
    }

    @Test
    @DisplayName("그룹은 7명까지 참여 중이면 한 명 더 받을 수 있고, 8명이면 더 받을 수 없다.")
    void validateGroupCapacity() {
        assertThatCode(() -> GroupJoinPolicy.validateGroupCapacity(7)).doesNotThrowAnyException();
        assertThatThrownBy(() -> GroupJoinPolicy.validateGroupCapacity(8))
            .isInstanceOf(GeneralException.class)
            .extracting("status")
            .isEqualTo(ErrorStatus.GROUP_CAPACITY_EXCEEDED);
    }
}
