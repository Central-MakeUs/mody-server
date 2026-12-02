package cmc.mody.challenge.application;

import cmc.mody.challenge.application.dto.ImageCropRegionResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeDetailResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeListResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeParticipantResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeProofCreateCommand;
import cmc.mody.challenge.application.dto.WeeklyChallengeProofCreateResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeProofListResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeProofResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeShareResult;
import cmc.mody.challenge.application.dto.WeeklyChallengeSummaryResult;
import cmc.mody.challenge.domain.Challenge;
import cmc.mody.challenge.domain.ChallengeProof;
import cmc.mody.challenge.domain.ChallengeType;
import cmc.mody.challenge.domain.GlobalWeeklyChallenge;
import cmc.mody.challenge.domain.GroupChallenge;
import cmc.mody.challenge.domain.GroupChallengeStatus;
import cmc.mody.challenge.infrastructure.repository.ChallengeProofRepository;
import cmc.mody.challenge.infrastructure.repository.ChallengeRepository;
import cmc.mody.challenge.infrastructure.repository.GlobalWeeklyChallengeRepository;
import cmc.mody.challenge.infrastructure.repository.GroupChallengeRepository;
import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.domain.ImageCrop;
import cmc.mody.common.id.IdGenerator;
import cmc.mody.common.image.ImageVariantRequestedEvent;
import cmc.mody.common.image.PhotoUrlResolver;
import cmc.mody.common.upload.ImageObjectStorage;
import cmc.mody.common.upload.ImageUrlResolver;
import cmc.mody.grouping.domain.GroupMember;
import cmc.mody.grouping.domain.GroupMemberStatus;
import cmc.mody.grouping.domain.ModyGroup;
import cmc.mody.grouping.infrastructure.repository.GroupMemberRepository;
import cmc.mody.grouping.infrastructure.repository.ModyGroupRepository;
import cmc.mody.member.domain.Member;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import cmc.mody.notification.application.NotificationRequestService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class WeeklyChallengeService {
    private final IdGenerator idGenerator;
    private final MemberRepository memberRepository;
    private final ModyGroupRepository modyGroupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final ChallengeRepository challengeRepository;
    private final GlobalWeeklyChallengeRepository globalWeeklyChallengeRepository;
    private final GroupChallengeRepository groupChallengeRepository;
    private final ChallengeProofRepository challengeProofRepository;
    private final NotificationRequestService notificationRequestService;
    private final ImageUrlResolver imageUrlResolver;
    private final ImageObjectStorage imageObjectStorage;
    private final WeeklyChallengeShareImageGenerator shareImageGenerator;
    private final ApplicationEventPublisher eventPublisher;
    private final PhotoUrlResolver photoUrlResolver;

    @Transactional(readOnly = true)
    public WeeklyChallengeListResult getWeeklyChallenges(Long memberId, Long groupId) {
        validateGroupMembership(memberId, groupId);
        LocalDate today = LocalDate.now();
        List<Challenge> weeklyChallenges = getWeeklyChallenges();
        List<GroupChallenge> groupChallenges = getCurrentWeeklyGroupChallenges(groupId, weeklyChallenges, today);
        if (groupChallenges.isEmpty()) {
            return new WeeklyChallengeListResult(List.of());
        }

        Map<Long, Challenge> challengesById = weeklyChallenges.stream()
            .collect(Collectors.toMap(Challenge::getId, Function.identity()));
        Map<Long, List<ChallengeProof>> proofsByGroupChallengeId = getProofsByGroupChallengeId(groupChallenges);
        Map<Long, GroupMember> membersById = getJoinedGroupMembersById(groupId);
        return new WeeklyChallengeListResult(groupChallenges.stream()
            .map(groupChallenge -> toWeeklyChallengeSummary(
                groupChallenge,
                challengesById.get(groupChallenge.getChallengeId()),
                proofsByGroupChallengeId.getOrDefault(groupChallenge.getId(), List.of()),
                membersById,
                today
            ))
            .toList());
    }

    @Transactional(readOnly = true)
    public WeeklyChallengeDetailResult getWeeklyChallengeDetail(Long memberId, Long challengeId) {
        validateMember(memberId);
        Challenge challenge = getWeeklyChallenge(challengeId);
        GlobalWeeklyChallenge globalWeeklyChallenge = getGlobalWeeklyChallengeOf(challengeId);
        return new WeeklyChallengeDetailResult(
            challenge.getId(),
            challenge.getTitle(),
            challenge.getDescription(),
            globalWeeklyChallenge.remainingDaysFrom(LocalDate.now())
        );
    }

    @Transactional(readOnly = true)
    public WeeklyChallengeProofListResult getWeeklyChallengeProofs(
        Long memberId,
        Long groupId,
        Long groupChallengeId
    ) {
        validateGroupMembership(memberId, groupId);
        GroupChallenge groupChallenge = getWeeklyGroupChallenge(groupId, groupChallengeId);
        Map<Long, GroupMember> membersById = getJoinedGroupMembersById(groupId);
        List<WeeklyChallengeProofResult> proofs = challengeProofRepository
            .findByGroupChallengeIdAndDeletedAtIsNullOrderByUploadedAtAscIdAsc(groupChallenge.getId())
            .stream()
            .map(proof -> toWeeklyChallengeProof(proof, membersById.get(proof.getMemberId())))
            .toList();
        return new WeeklyChallengeProofListResult(proofs);
    }

    @Transactional
    public WeeklyChallengeProofCreateResult createWeeklyChallengeProof(
        Long memberId,
        Long groupId,
        Long groupChallengeId,
        WeeklyChallengeProofCreateCommand command
    ) {
        ModyGroup group = validateGroupMembership(memberId, groupId);
        GroupChallenge groupChallenge = getWeeklyGroupChallenge(groupId, groupChallengeId);
        LocalDateTime now = LocalDateTime.now();
        groupChallenge.validateProofAcceptableOn(now.toLocalDate());
        validateNotProvedYet(groupChallenge, memberId);

        ChallengeProof proof = challengeProofRepository.save(command.toEntity(
            idGenerator.nextId(),
            groupChallenge.getId(),
            memberId,
            now
        ));
        eventPublisher.publishEvent(new ImageVariantRequestedEvent(proof.getImageKey()));
        completeIfAllMembersProved(groupChallenge, group.getName(), now);
        log.info("weekly challenge proved proofId={} groupChallengeId={} groupId={} imageKey={} crop={}",
            proof.getId(), groupChallenge.getId(), groupId, command.imageKey(), command.imageCropRegion());
        return new WeeklyChallengeProofCreateResult(
            proof.getId(),
            groupChallenge.getId(),
            photoUrlResolver.display(proof.getImageKey()),
            ImageCropRegionResult.from(proof)
        );
    }

    @Transactional(readOnly = true)
    public WeeklyChallengeShareResult shareWeeklyChallenge(Long memberId, Long groupId, Long groupChallengeId) {
        validateGroupMembership(memberId, groupId);
        GroupChallenge groupChallenge = getWeeklyGroupChallenge(groupId, groupChallengeId);
        Challenge challenge = getWeeklyChallenge(groupChallenge.getChallengeId());
        groupChallenge.validateShareable();

        List<ChallengeProof> proofs = getProofsOrThrow(groupChallenge);
        WeeklyChallengeShareImageGenerator.GridSize gridSize = shareImageGenerator.calculateGridSize(proofs.size());
        String shareImageKey = shareImageKey(groupId, groupChallengeId);
        if (!imageObjectStorage.exists(shareImageKey)) {
            byte[] sharedImage = generateShareImage(groupId, challenge, proofs, gridSize);
            imageObjectStorage.write(shareImageKey, sharedImage, "image/jpeg");
        }
        return new WeeklyChallengeShareResult(
            imageObjectStorage.toUrl(shareImageKey),
            null,
            gridSize.rows(),
            gridSize.columns()
        );
    }

    private List<ChallengeProof> getProofsOrThrow(GroupChallenge groupChallenge) {
        List<ChallengeProof> proofs = challengeProofRepository
            .findByGroupChallengeIdAndDeletedAtIsNullOrderByUploadedAtAscIdAsc(groupChallenge.getId());
        if (proofs.isEmpty()) {
            throw new GeneralException(ErrorStatus.CHALLENGE_PROOF_NOT_FOUND);
        }
        return proofs;
    }

    private byte[] generateShareImage(
        Long groupId,
        Challenge challenge,
        List<ChallengeProof> proofs,
        WeeklyChallengeShareImageGenerator.GridSize gridSize
    ) {
        Map<Long, GroupMember> membersById = getJoinedGroupMembersById(groupId);
        List<WeeklyChallengeShareImageGenerator.ShareImageSource> sources = proofs.stream()
            .map(proof -> toShareImageSource(proof, membersById.get(proof.getMemberId())))
            .toList();
        return shareImageGenerator.generate(challenge.getTitle(), challenge.getDescription(), sources, gridSize);
    }

    private WeeklyChallengeShareImageGenerator.ShareImageSource toShareImageSource(
        ChallengeProof proof,
        GroupMember groupMember
    ) {
        if (groupMember == null) {
            throw new GeneralException(ErrorStatus.GROUP_MEMBER_NOT_FOUND);
        }
        return new WeeklyChallengeShareImageGenerator.ShareImageSource(
            imageObjectStorage.read(proof.getImageKey()),
            toGeneratorCropRegion(proof),
            groupMember.getDisplayNickname(),
            readProfileImage(groupMember.getDisplayProfileImageKey())
        );
    }

    private WeeklyChallengeShareImageGenerator.ImageCropRegion toGeneratorCropRegion(ChallengeProof proof) {
        if (!proof.hasCropRegion()) {
            return null;
        }
        ImageCrop crop = proof.getImageCrop();
        return new WeeklyChallengeShareImageGenerator.ImageCropRegion(
            crop.getX(), crop.getY(), crop.getWidth(), crop.getHeight()
        );
    }

    private byte[] readProfileImage(String imageKey) {
        if (imageKey == null || imageKey.isBlank() || isExternalUrl(imageKey)) {
            return null;
        }
        try {
            if (!imageObjectStorage.exists(imageKey)) {
                return null;
            }
            return imageObjectStorage.read(imageKey);
        } catch (GeneralException e) {
            return null;
        }
    }

    private boolean isExternalUrl(String imageKey) {
        return imageKey.startsWith("http://") || imageKey.startsWith("https://");
    }

    private void validateNotProvedYet(GroupChallenge groupChallenge, Long memberId) {
        boolean alreadyProved = challengeProofRepository.existsByGroupChallengeIdAndMemberIdAndDeletedAtIsNull(
            groupChallenge.getId(),
            memberId
        );
        if (alreadyProved) {
            throw new GeneralException(ErrorStatus.CHALLENGE_PROOF_ALREADY_EXISTS);
        }
    }

    private void completeIfAllMembersProved(GroupChallenge groupChallenge, String groupName, LocalDateTime now) {
        if (!allJoinedMembersProved(groupChallenge)) {
            return;
        }
        groupChallenge.complete(now);
        notificationRequestService.requestWeeklyChallengeCompleted(
            groupChallenge.getGroupId(),
            groupName,
            groupChallenge.getId()
        );
    }

    /** 그룹원이 아무도 없으면 완료하지 않는다. */
    private boolean allJoinedMembersProved(GroupChallenge groupChallenge) {
        long joinedMemberCount = groupMemberRepository.countByGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
            groupChallenge.getGroupId(),
            GroupMemberStatus.JOINED
        );
        if (joinedMemberCount == 0) {
            return false;
        }
        long proofCount = challengeProofRepository.countByGroupChallengeIdAndDeletedAtIsNull(groupChallenge.getId());
        return proofCount >= joinedMemberCount;
    }

    private GlobalWeeklyChallenge getGlobalWeeklyChallengeOf(Long challengeId) {
        return globalWeeklyChallengeRepository.findByChallengeIdAndDeletedAtIsNull(challengeId)
            .or(() -> findGlobalWeeklyChallengeByGroupCopy(challengeId))
            .orElseThrow(() -> new GeneralException(ErrorStatus.CHALLENGE_NOT_FOUND));
    }

    /** 그룹별 사본 challengeId로 들어온 상세 조회는 사본이 가리키는 원본으로 찾는다. */
    private Optional<GlobalWeeklyChallenge> findGlobalWeeklyChallengeByGroupCopy(Long challengeId) {
        return groupChallengeRepository
            .findFirstByChallengeIdAndGlobalWeeklyChallengeIdIsNotNullAndDeletedAtIsNull(challengeId)
            .flatMap(groupChallenge -> globalWeeklyChallengeRepository.findByIdAndDeletedAtIsNull(
                groupChallenge.getGlobalWeeklyChallengeId()
            ));
    }

    private Map<Long, List<ChallengeProof>> getProofsByGroupChallengeId(List<GroupChallenge> groupChallenges) {
        return challengeProofRepository
            .findByGroupChallengeIdInAndDeletedAtIsNullOrderByUploadedAtAscIdAsc(groupChallengeIds(groupChallenges))
            .stream()
            .collect(Collectors.groupingBy(ChallengeProof::getGroupChallengeId));
    }

    private List<GroupChallenge> getCurrentWeeklyGroupChallenges(
        Long groupId,
        List<Challenge> weeklyChallenges,
        LocalDate today
    ) {
        List<Long> weeklyChallengeIds = challengeIds(weeklyChallenges);
        if (weeklyChallengeIds.isEmpty()) {
            return List.of();
        }

        return groupChallengeRepository
            .findByGroupIdAndChallengeIdInAndGroupChallengeStatusInAndStartsOnLessThanEqualAndEndsOnGreaterThanEqualAndDeletedAtIsNullOrderByEndsOnAscIdAsc(
                groupId,
                weeklyChallengeIds,
                List.of(GroupChallengeStatus.IN_PROGRESS, GroupChallengeStatus.COMPLETED),
                today,
                today
            );
    }

    private List<Challenge> getWeeklyChallenges() {
        return challengeRepository.findByChallengeTypeAndDeletedAtIsNull(ChallengeType.PHOTO)
            .stream()
            .toList();
    }

    private List<Long> challengeIds(List<Challenge> challenges) {
        return challenges.stream()
            .map(Challenge::getId)
            .toList();
    }

    private WeeklyChallengeSummaryResult toWeeklyChallengeSummary(
        GroupChallenge groupChallenge,
        Challenge challenge,
        List<ChallengeProof> proofs,
        Map<Long, GroupMember> membersById,
        LocalDate today
    ) {
        if (challenge == null) {
            throw new GeneralException(ErrorStatus.CHALLENGE_NOT_FOUND);
        }
        List<GroupMember> participants = randomizedParticipants(proofs, membersById);
        return new WeeklyChallengeSummaryResult(
            groupChallenge.getId(),
            challenge.getId(),
            challenge.getTitle(),
            groupChallenge.getDueDayOfWeek().name(),
            groupChallenge.getStartsOn(),
            groupChallenge.getEndsOn(),
            groupChallenge.remainingDaysFrom(today),
            groupChallenge.isCompleted(),
            proofs.size(),
            representativeParticipantNickname(participants),
            representativeParticipants(participants)
        );
    }

    private List<GroupMember> randomizedParticipants(List<ChallengeProof> proofs, Map<Long, GroupMember> membersById) {
        List<GroupMember> participants = new ArrayList<>(proofs.stream()
            .map(proof -> membersById.get(proof.getMemberId()))
            .filter(member -> member != null)
            .toList());
        Collections.shuffle(participants);
        return participants;
    }

    private String representativeParticipantNickname(List<GroupMember> participants) {
        return participants.stream()
            .map(GroupMember::getDisplayNickname)
            .findFirst()
            .orElse(null);
    }

    private List<WeeklyChallengeParticipantResult> representativeParticipants(List<GroupMember> participants) {
        return participants.stream()
            .limit(3)
            .map(member -> new WeeklyChallengeParticipantResult(
                member.getMemberId(),
                member.getDisplayNickname(),
                imageUrlResolver.resolve(member.getDisplayProfileImageKey())
            ))
            .toList();
    }

    private WeeklyChallengeProofResult toWeeklyChallengeProof(ChallengeProof proof, GroupMember groupMember) {
        if (groupMember == null) {
            throw new GeneralException(ErrorStatus.GROUP_MEMBER_NOT_FOUND);
        }
        return new WeeklyChallengeProofResult(
            proof.getId(),
            photoUrlResolver.display(proof.getImageKey()),
            ImageCropRegionResult.from(proof),
            groupMember.getMemberId(),
            groupMember.getDisplayNickname(),
            imageUrlResolver.resolve(groupMember.getDisplayProfileImageKey())
        );
    }

    private GroupChallenge getWeeklyGroupChallenge(Long groupId, Long groupChallengeId) {
        GroupChallenge groupChallenge = groupChallengeRepository.findByIdAndGroupIdAndDeletedAtIsNull(
            groupChallengeId,
            groupId
        ).orElseThrow(() -> new GeneralException(ErrorStatus.CHALLENGE_NOT_FOUND));
        getWeeklyChallenge(groupChallenge.getChallengeId());
        return groupChallenge;
    }

    private Challenge getWeeklyChallenge(Long challengeId) {
        return challengeRepository.findByIdAndChallengeTypeAndDeletedAtIsNull(challengeId, ChallengeType.PHOTO)
            .orElseThrow(() -> new GeneralException(ErrorStatus.CHALLENGE_NOT_FOUND));
    }

    private Map<Long, GroupMember> getJoinedGroupMembersById(Long groupId) {
        return groupMemberRepository
            .findByGroupIdAndGroupMemberStatusAndDeletedAtIsNullOrderByJoinedAtAsc(groupId, GroupMemberStatus.JOINED)
            .stream()
            .collect(Collectors.toMap(GroupMember::getMemberId, Function.identity()));
    }

    private List<Long> groupChallengeIds(List<GroupChallenge> groupChallenges) {
        return groupChallenges.stream()
            .map(GroupChallenge::getId)
            .toList();
    }

    private void validateMember(Long memberId) {
        memberRepository.findById(memberId)
            .filter(Member::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    private ModyGroup validateGroupMembership(Long memberId, Long groupId) {
        validateMember(memberId);
        ModyGroup group = modyGroupRepository.findById(groupId)
            .filter(ModyGroup::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.GROUP_NOT_FOUND));
        boolean joined = groupMemberRepository.existsByMemberIdAndGroupIdAndGroupMemberStatusAndDeletedAtIsNull(
            memberId,
            groupId,
            GroupMemberStatus.JOINED
        );
        if (!joined) {
            throw new GeneralException(ErrorStatus.GROUP_MEMBER_NOT_FOUND);
        }
        return group;
    }

    private String shareImageKey(Long groupId, Long groupChallengeId) {
        return "weekly-challenge-shares/v2/" + groupId + "/" + groupChallengeId + ".jpg";
    }
}
