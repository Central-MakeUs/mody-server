package cmc.mody.mypage.application.dto;

import cmc.mody.member.domain.Member;
import cmc.mody.member.domain.SocialAccount;
import java.time.LocalDate;

public record ProfileResult(String loginType, String name, LocalDate birthDate) {
    public static ProfileResult of(SocialAccount socialAccount, Member member) {
        return new ProfileResult(socialAccount.getLoginType().name(), member.getNickname(), member.getBirthDate());
    }
}
