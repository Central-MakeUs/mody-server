package cmc.mody.mypage.application.dto;

import cmc.mody.grouping.domain.GroupMember;

public record GroupMemberResult(Long memberId, String nickname, String profileImageUrl) {
    public static GroupMemberResult of(GroupMember groupMember, String profileImageUrl) {
        return new GroupMemberResult(groupMember.getMemberId(), groupMember.getDisplayNickname(), profileImageUrl);
    }
}
