package cmc.mody.admin.application.dto;

import java.time.LocalDate;

/** 관리자 피드 목록과 요약이 함께 쓰는 조건. null인 조건은 걸지 않는다. */
public record AdminFeedFilter(
    LocalDate from,
    LocalDate to,
    String type,
    Long memberId,
    Long groupId,
    Long groupChallengeId,
    Long globalWeeklyChallengeId,
    String keyword
) {
}
