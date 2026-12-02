package cmc.mody.mypage.application.dto;

import cmc.mody.member.domain.Member;
import java.time.LocalDate;

public record ProfileUpdateResult(String nickname, LocalDate birthDate, String profileImageUrl) {
    public static ProfileUpdateResult of(Member member, String profileImageUrl) {
        return new ProfileUpdateResult(member.getNickname(), member.getBirthDate(), profileImageUrl);
    }
}
