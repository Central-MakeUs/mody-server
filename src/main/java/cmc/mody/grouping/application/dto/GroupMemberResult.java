package cmc.mody.grouping.application.dto;

public record GroupMemberResult(Long memberId, String nickname, String profileImageUrl, int unreadRecordCount) {
}
