package cmc.mody.admin.application.dto;

import java.time.LocalDate;

/**
 * 관리자 주간 챌린지 현황 조건. 기간과 겹치는 챌린지를 찾는다.
 * groupId가 있으면 그 그룹의 챌린지만, phase는 ALL·ACTIVE·UPCOMING·ENDED다.
 */
public record AdminWeeklyChallengeFilter(LocalDate from, LocalDate to, Long groupId, String phase, String keyword) {
}
