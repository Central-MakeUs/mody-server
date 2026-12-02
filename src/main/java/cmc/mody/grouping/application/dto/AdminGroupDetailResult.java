package cmc.mody.grouping.application.dto;

import java.util.List;

public record AdminGroupDetailResult(Long groupId, String name, String code, List<AdminGroupMemberResult> members) {
}
