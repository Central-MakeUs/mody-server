package cmc.mody.member.domain;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "member")
public class Member extends BaseEntity {
    public static final int MAX_NICKNAME_LENGTH = 14;
    public static final int MAX_PROFILE_IMAGE_KEY_LENGTH = 2048;
    private static final String PROFILE_IMAGE_KEY_PREFIX = "profiles/";
    private static final String FALLBACK_NICKNAME_PREFIX = "mody";
    private static final int FALLBACK_NICKNAME_SUFFIX_LENGTH = 10;

    @Column(nullable = false, length = MAX_NICKNAME_LENGTH)
    private String nickname;

    @Column
    private LocalDate birthDate;

    @Column(precision = 5, scale = 2)
    private BigDecimal targetWeightKg;

    @Column(name = "profile_image_key", length = MAX_PROFILE_IMAGE_KEY_LENGTH)
    private String profileImageKey;

    @Column(name = "group_onboarding_completed", nullable = false)
    private boolean groupOnboardingCompleted = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private HealthConnectionStatus healthConnectionStatus = HealthConnectionStatus.DISCONNECTED;

    public Member(Long id, String nickname, LocalDate birthDate, BigDecimal targetWeightKg) {
        super(id);
        this.nickname = nickname;
        this.birthDate = birthDate;
        this.targetWeightKg = targetWeightKg;
    }

    private Member(
        Long id,
        String nickname,
        LocalDate birthDate,
        BigDecimal targetWeightKg,
        String profileImageKey
    ) {
        this(id, nickname, birthDate, targetWeightKg);
        this.profileImageKey = profileImageKey;
    }

    public static Member oauthMember(Long id, String nickname, String profileImageUrl) {
        return new Member(id, nickname, null, null, profileImageUrl);
    }

    /** 소셜 가입. 제공자 닉네임이 없으면 `mody` + 회원 id 끝 10자리, 길면 최대 길이까지 자른다. 프로필 이미지 URL이 너무 길면 비운다. */
    public static Member signUpWithOAuth(Long id, String providerNickname, String profileImageUrl) {
        return oauthMember(id, oauthNickname(providerNickname, id), sanitizeProfileImageKey(profileImageUrl));
    }

    private static String sanitizeProfileImageKey(String profileImageKey) {
        if (profileImageKey == null
            || profileImageKey.isBlank()
            || profileImageKey.length() > MAX_PROFILE_IMAGE_KEY_LENGTH) {
            return null;
        }
        return profileImageKey;
    }

    private static String oauthNickname(String providerNickname, Long id) {
        if (providerNickname != null && !providerNickname.isBlank()) {
            return providerNickname.length() > MAX_NICKNAME_LENGTH
                ? providerNickname.substring(0, MAX_NICKNAME_LENGTH)
                : providerNickname;
        }
        String idText = String.valueOf(id);
        String suffix = idText.length() > FALLBACK_NICKNAME_SUFFIX_LENGTH
            ? idText.substring(idText.length() - FALLBACK_NICKNAME_SUFFIX_LENGTH)
            : idText;
        return FALLBACK_NICKNAME_PREFIX + suffix;
    }

    /** 온보딩 개인 정보 입력. 한 번 마친 회원은 다시 할 수 없다. */
    public void completeProfile(String nickname, LocalDate birthDate, BigDecimal targetWeightKg) {
        if (isPersonalInfoCompleted()) {
            throw new GeneralException(ErrorStatus.MEMBER_PROFILE_ALREADY_COMPLETED);
        }
        this.nickname = nickname;
        this.birthDate = birthDate;
        this.targetWeightKg = targetWeightKg;
    }

    public void updateTargetWeight(BigDecimal targetWeightKg) {
        this.targetWeightKg = targetWeightKg;
    }

    public void updateProfile(String nickname, LocalDate birthDate) {
        this.nickname = nickname;
        this.birthDate = birthDate;
    }

    public void updateProfileImage(String profileImageKey) {
        String sanitized = sanitizeProfileImageKey(profileImageKey);
        if (sanitized != null) {
            this.profileImageKey = sanitized;
        }
    }

    public void clearProfileImage() {
        this.profileImageKey = null;
    }

    /**
     * 마이페이지에서 올린 프로필 이미지로 바꾼다. 빈 값이면 이미지를 지운다.
     * 업로드 키는 본인 경로(profiles/{memberId}/)여야 한다.
     */
    public void changeProfileImage(String imageKey) {
        if (imageKey.isBlank()) {
            clearProfileImage();
            return;
        }
        if (!imageKey.startsWith(PROFILE_IMAGE_KEY_PREFIX + getId() + "/")) {
            throw new GeneralException(ErrorStatus.MYPAGE_PROFILE_IMAGE_INVALID);
        }
        this.profileImageKey = imageKey;
    }

    public void updateHealthConnection(boolean connected) {
        this.healthConnectionStatus = connected
            ? HealthConnectionStatus.CONNECTED
            : HealthConnectionStatus.DISCONNECTED;
    }

    public void completeGroupOnboarding() {
        this.groupOnboardingCompleted = true;
    }

    public boolean isPersonalInfoCompleted() {
        return birthDate != null && targetWeightKg != null;
    }

    /** 가입한 날을 1일째로 센 함께한 날 수. 가입 시각이 없으면 0이다. */
    public int daysTogether(LocalDate today) {
        if (getCreatedAt() == null) {
            return 0;
        }
        long days = ChronoUnit.DAYS.between(getCreatedAt().toLocalDate(), today) + 1;
        return Math.toIntExact(Math.max(days, 1));
    }
}
