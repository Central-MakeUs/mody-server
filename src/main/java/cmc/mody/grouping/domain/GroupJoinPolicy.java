package cmc.mody.grouping.domain;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;

/** 그룹 참여 인원 규칙. 개수는 저장소에서 세어 넘긴다. */
public final class GroupJoinPolicy {
    public static final int MAX_GROUP_COUNT_PER_MEMBER = 4;
    public static final int MAX_MEMBER_COUNT_PER_GROUP = 8;

    private GroupJoinPolicy() {
    }

    /** 회원은 최대 4개 그룹에 참여할 수 있다. */
    public static void validateJoinableGroupCount(long joinedGroupCount) {
        if (joinedGroupCount >= MAX_GROUP_COUNT_PER_MEMBER) {
            throw new GeneralException(ErrorStatus.GROUP_LIMIT_EXCEEDED);
        }
    }

    /** 그룹에는 최대 8명이 참여할 수 있다. */
    public static void validateGroupCapacity(long joinedMemberCount) {
        if (joinedMemberCount >= MAX_MEMBER_COUNT_PER_GROUP) {
            throw new GeneralException(ErrorStatus.GROUP_CAPACITY_EXCEEDED);
        }
    }
}
