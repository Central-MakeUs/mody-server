package cmc.mody.mypage.application.dto;

import cmc.mody.member.domain.Member;

public record MyInfoResult(
    Long memberId,
    String nickname,
    String profileImageUrl,
    int daysTogether,
    boolean personalInfoCompleted,
    boolean groupOnboardingCompleted,
    boolean mainAccessible
) {
    public static MyInfoResult of(Member member, String profileImageUrl, int daysTogether, boolean mainAccessible) {
        return new MyInfoResult(
            member.getId(),
            member.getNickname(),
            profileImageUrl,
            daysTogether,
            member.isPersonalInfoCompleted(),
            member.isGroupOnboardingCompleted(),
            mainAccessible
        );
    }
}
