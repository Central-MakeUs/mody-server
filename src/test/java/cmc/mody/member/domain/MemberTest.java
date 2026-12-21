package cmc.mody.member.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class MemberTest {
    private static final long MEMBER_ID = 1L;

    @Test
    @DisplayName("개인 정보를 아직 입력하지 않은 회원은 온보딩 프로필을 완료할 수 있다.")
    void completeProfile() {
        Member member = Member.oauthMember(MEMBER_ID, "카카오닉네임", null);

        member.completeProfile("모디", LocalDate.of(2000, 1, 1), BigDecimal.valueOf(55));

        assertThat(member.isPersonalInfoCompleted()).isTrue();
        assertThat(member.getNickname()).isEqualTo("모디");
    }

    @Test
    @DisplayName("이미 개인 정보를 입력한 회원은 온보딩 프로필을 다시 완료할 수 없다.")
    void rejectCompletedProfile() {
        Member member = new Member(MEMBER_ID, "모디", LocalDate.of(2000, 1, 1), BigDecimal.valueOf(55));

        assertThatThrownBy(() -> member.completeProfile("다른", LocalDate.of(1999, 1, 1), BigDecimal.ONE))
            .isInstanceOfSatisfying(GeneralException.class,
                e -> assertThat(e.getStatus()).isEqualTo(ErrorStatus.MEMBER_PROFILE_ALREADY_COMPLETED));
        assertThat(member.getNickname()).isEqualTo("모디");
    }

    @Test
    @DisplayName("본인 경로의 프로필 이미지 키로 바꾼다.")
    void changeProfileImage() {
        Member member = Member.oauthMember(MEMBER_ID, "모디", null);

        member.changeProfileImage("profiles/1/new.jpg");

        assertThat(member.getProfileImageKey()).isEqualTo("profiles/1/new.jpg");
    }

    @Test
    @DisplayName("빈 이미지 키로 바꾸면 프로필 이미지를 지운다.")
    void clearProfileImageWithBlankKey() {
        Member member = Member.oauthMember(MEMBER_ID, "모디", "profiles/1/old.jpg");

        member.changeProfileImage(" ");

        assertThat(member.getProfileImageKey()).isNull();
    }

    @Test
    @DisplayName("다른 회원 경로의 이미지 키는 MYPAGE_PROFILE_IMAGE_INVALID로 거절하고 기존 이미지를 유지한다.")
    void rejectOtherMembersImageKey() {
        Member member = Member.oauthMember(MEMBER_ID, "모디", "profiles/1/old.jpg");

        assertThatThrownBy(() -> member.changeProfileImage("profiles/12/new.jpg"))
            .isInstanceOfSatisfying(GeneralException.class,
                e -> assertThat(e.getStatus()).isEqualTo(ErrorStatus.MYPAGE_PROFILE_IMAGE_INVALID));
        assertThat(member.getProfileImageKey()).isEqualTo("profiles/1/old.jpg");
    }

    @Test
    @DisplayName("함께한 날은 가입한 날을 1일째로 센다.")
    void daysTogether() {
        Member member = Member.oauthMember(MEMBER_ID, "모디", null);
        ReflectionTestUtils.setField(member, "createdAt", LocalDateTime.of(2026, 11, 30, 23, 59));

        assertThat(member.daysTogether(LocalDate.of(2026, 11, 30))).isEqualTo(1);
        assertThat(member.daysTogether(LocalDate.of(2026, 12, 2))).isEqualTo(3);
    }

    @Test
    @DisplayName("가입 시각이 없으면 함께한 날은 0이다.")
    void daysTogetherWithoutCreatedAt() {
        Member member = Member.oauthMember(MEMBER_ID, "모디", null);

        assertThat(member.daysTogether(LocalDate.of(2026, 12, 2))).isZero();
    }

    @Test
    @DisplayName("소셜 가입은 제공자 닉네임을 쓰고, 최대 길이를 넘으면 자른다.")
    void signUpWithOAuthUsesProviderNickname() {
        assertThat(Member.signUpWithOAuth(MEMBER_ID, "카카오닉네임", null).getNickname()).isEqualTo("카카오닉네임");
        assertThat(Member.signUpWithOAuth(MEMBER_ID, "가".repeat(20), null).getNickname())
            .isEqualTo("가".repeat(Member.MAX_NICKNAME_LENGTH));
    }

    @Test
    @DisplayName("제공자 닉네임이 없으면 mody와 회원 id 끝 10자리로 닉네임을 만든다.")
    void signUpWithOAuthFallsBackToIdNickname() {
        assertThat(Member.signUpWithOAuth(7_399_359_383_552L, null, null).getNickname()).isEqualTo("mody9359383552");
        assertThat(Member.signUpWithOAuth(42L, " ", null).getNickname()).isEqualTo("mody42");
    }

    @Test
    @DisplayName("소셜 가입 시 500자를 넘는 긴 프로필 URL은 허용 길이까지 저장하고, 최대 길이를 넘으면 비운다.")
    void signUpWithOAuthHandlesLongProfileImageUrl() {
        String longUrl = "https://lh3.googleusercontent.com/" + "a".repeat(600);
        String tooLongUrl = "https://lh3.googleusercontent.com/" + "a".repeat(Member.MAX_PROFILE_IMAGE_KEY_LENGTH);

        assertThat(Member.signUpWithOAuth(MEMBER_ID, "모디", longUrl).getProfileImageKey()).isEqualTo(longUrl);
        assertThat(Member.signUpWithOAuth(MEMBER_ID, "모디", tooLongUrl).getProfileImageKey()).isNull();
    }

    @Test
    @DisplayName("소셜 프로필 이미지 동기화 시 최대 길이를 넘는 URL은 무시하고 기존 이미지를 유지한다.")
    void updateProfileImageIgnoresTooLongUrl() {
        Member member = Member.oauthMember(MEMBER_ID, "모디", "profiles/1/old.jpg");
        String tooLongUrl = "https://lh3.googleusercontent.com/" + "a".repeat(Member.MAX_PROFILE_IMAGE_KEY_LENGTH);

        member.updateProfileImage(tooLongUrl);

        assertThat(member.getProfileImageKey()).isEqualTo("profiles/1/old.jpg");
    }
}
