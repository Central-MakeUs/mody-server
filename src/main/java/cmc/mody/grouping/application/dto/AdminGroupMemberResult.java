package cmc.mody.grouping.application.dto;

import java.time.LocalDateTime;

public record AdminGroupMemberResult(Long memberId, String nickname, String profileImageKey, LocalDateTime joinedAt) {
}
