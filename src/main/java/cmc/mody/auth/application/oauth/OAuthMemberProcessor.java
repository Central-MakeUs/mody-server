package cmc.mody.auth.application.oauth;

import cmc.mody.auth.application.oauth.dto.OAuthMemberResult;
import cmc.mody.auth.application.oauth.dto.OAuthProfile;
import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.id.IdGenerator;
import cmc.mody.grouping.domain.GroupMemberStatus;
import cmc.mody.grouping.infrastructure.repository.GroupMemberRepository;
import cmc.mody.member.domain.Member;
import cmc.mody.member.domain.SocialAccount;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import cmc.mody.member.infrastructure.repository.SocialAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class OAuthMemberProcessor {
    private final IdGenerator idGenerator;
    private final MemberRepository memberRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final GroupMemberRepository groupMemberRepository;

    /** 소셜 계정으로 회원을 찾고, 없으면 가입시킨다. */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public OAuthMemberResult ensure(OAuthProfile profile) {
        validateIdentifiable(profile);
        return socialAccountRepository.findByLoginTypeAndProviderUserIdAndDeletedAtIsNull(
                profile.loginType(),
                profile.providerUserId()
            )
            .map(account -> loginExistingMember(account.getMemberId(), profile))
            .orElseGet(() -> signUp(profile));
    }

    private void validateIdentifiable(OAuthProfile profile) {
        if (profile == null || !profile.isIdentifiable()) {
            throw new GeneralException(ErrorStatus.INVALID_OAUTH_PROFILE);
        }
    }

    private OAuthMemberResult loginExistingMember(Long memberId, OAuthProfile profile) {
        Member member = getMember(memberId);
        syncProfileImage(member, profile);
        boolean personalInfoCompleted = member.isPersonalInfoCompleted();
        return new OAuthMemberResult(
            memberId,
            personalInfoCompleted,
            personalInfoCompleted && hasJoinedGroup(memberId),
            member.isGroupOnboardingCompleted()
        );
    }

    /** 제공자 프로필 사진으로 회원과 참여 중인 그룹의 표시 사진을 갱신한다. */
    private void syncProfileImage(Member member, OAuthProfile profile) {
        member.updateProfileImage(profile.profileImageUrl());
        groupMemberRepository.findByMemberIdAndGroupMemberStatusAndDeletedAtIsNull(
                member.getId(),
                GroupMemberStatus.JOINED
            )
            .forEach(groupMember -> groupMember.updateDisplayProfileImageKey(member.getProfileImageKey()));
    }

    private OAuthMemberResult signUp(OAuthProfile profile) {
        Long memberId = idGenerator.nextId();
        memberRepository.save(Member.signUpWithOAuth(memberId, profile.nickname(), profile.profileImageUrl()));
        socialAccountRepository.save(new SocialAccount(
            idGenerator.nextId(),
            memberId,
            profile.loginType(),
            profile.providerUserId()
        ));
        log.info("member signed up memberId={} loginType={}", memberId, profile.loginType());
        return OAuthMemberResult.signedUp(memberId);
    }

    private Member getMember(Long memberId) {
        return memberRepository.findById(memberId)
            .filter(Member::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    private boolean hasJoinedGroup(Long memberId) {
        return groupMemberRepository.countByMemberIdAndGroupMemberStatusAndDeletedAtIsNull(
            memberId,
            GroupMemberStatus.JOINED
        ) > 0;
    }
}
