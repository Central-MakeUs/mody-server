package cmc.mody.grouping.application.dto;

import cmc.mody.grouping.domain.ModyGroup;

public record GroupJoinResult(Long groupId, String code, String name, int memberCount) {
    public static GroupJoinResult of(ModyGroup group, int memberCount) {
        return new GroupJoinResult(group.getId(), group.getCode(), group.getName(), memberCount);
    }
}
