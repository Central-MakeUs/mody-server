package cmc.mody.grouping.application.dto;

import cmc.mody.grouping.domain.ModyGroup;

public record GroupCreateResult(Long groupId, String code, String name) {
    public static GroupCreateResult from(ModyGroup group) {
        return new GroupCreateResult(group.getId(), group.getCode(), group.getName());
    }
}
