package cmc.mody.challenge.application;

import cmc.mody.challenge.application.dto.StepChallengeChangeCommand;
import cmc.mody.challenge.application.dto.StepChallengeChangeResult;
import cmc.mody.challenge.application.dto.StepChallengeOptionListResult;
import cmc.mody.challenge.application.dto.StepChallengeOptionResult;
import cmc.mody.challenge.application.dto.StepChallengeStatusResult;
import cmc.mody.challenge.application.dto.StepRankingListResult;
import cmc.mody.challenge.application.dto.StepRankingResult;
import cmc.mody.challenge.application.dto.StepRecordUpsertCommand;
import cmc.mody.challenge.application.dto.StepRecordUpsertResult;
import cmc.mody.challenge.application.dto.WalkedRegionListResult;
import cmc.mody.challenge.application.dto.WalkedRegionResult;
import cmc.mody.challenge.domain.Challenge;
import cmc.mody.challenge.domain.ChallengeType;
import cmc.mody.challenge.domain.GroupChallenge;
import cmc.mody.challenge.domain.GroupChallengeStatus;
import cmc.mody.challenge.domain.StepChallengeDetail;
import cmc.mody.challenge.domain.StepRecord;
import cmc.mody.challenge.domain.StepSource;
import cmc.mody.challenge.infrastructure.repository.ChallengeRepository;
import cmc.mody.challenge.infrastructure.repository.GroupChallengeRepository;
import cmc.mody.challenge.infrastructure.repository.StepChallengeDetailRepository;
import cmc.mody.challenge.infrastructure.repository.StepRecordRepository;
import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.id.IdGenerator;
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
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StepChallengeService {
    private final IdGenerator idGenerator;
    private final MemberRepository memberRepository;
    private final ModyGroupRepository modyGroupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final ChallengeRepository challengeRepository;
    private final StepChallengeDetailRepository stepChallengeDetailRepository;
    private final GroupChallengeRepository groupChallengeRepository;
    private final StepRecordRepository stepRecordRepository;
    private final ImageUrlResolver imageUrlResolver;
    private final NotificationRequestService notificationRequestService;

    @Transactional(readOnly = true)
    public StepChallengeStatusResult getCurrentStepChallenge(Long memberId, Long groupId) {
        validateGroupMembership(memberId, groupId);
        GroupChallenge groupChallenge = getDisplayedStepGroupChallenge(groupId);
        Challenge challenge = getStepChallenge(groupChallenge.getChallengeId());
        StepChallengeDetail detail = getStepChallengeDetail(challenge.getId());
        return toStatusResult(groupChallenge, challenge, detail, currentStepCount(groupChallenge));
    }

    @Transactional
    public void initializeDefaultStepChallenge(Long groupId) {
        List<Challenge> challenges = getStepChallenges();
        if (challenges.isEmpty() || findCurrentStepGroupChallenge(groupId, challengeIds(challenges)).isPresent()) {
            return;
        }
        findFirstStepChallenge(challenges)
            .ifPresent(challenge -> startStepChallenge(groupId, challenge.getId(), LocalDate.now()));
    }

    @Transactional(readOnly = true)
    public StepChallengeOptionListResult getStepChallengeOptions(Long memberId, Long groupId) {
        validateGroupMembership(memberId, groupId);
        List<Challenge> challenges = getStepChallenges();
        if (challenges.isEmpty()) {
            return new StepChallengeOptionListResult(List.of());
        }

        Long currentChallengeId = findCurrentStepGroupChallenge(groupId, challengeIds(challenges))
            .map(GroupChallenge::getChallengeId)
            .orElse(null);
        Set<Long> completedChallengeIds = findCompletedChallengeIds(groupId, challenges);
        return new StepChallengeOptionListResult(
            toStepChallengeOptions(challenges, currentChallengeId, completedChallengeIds)
        );
    }

    @Transactional(readOnly = true)
    public WalkedRegionListResult getWalkedRegions(Long memberId, Long groupId) {
        validateGroupMembership(memberId, groupId);
        List<Long> stepChallengeIds = getStepChallengeIds();
        if (stepChallengeIds.isEmpty()) {
            return new WalkedRegionListResult(List.of());
        }

        Map<Long, StepChallengeDetail> detailsByChallengeId = getStepChallengeDetailsByChallengeId(stepChallengeIds);
        List<WalkedRegionResult> regions = findCompletedStepGroupChallenges(groupId, stepChallengeIds)
            .stream()
            .map(groupChallenge -> detailsByChallengeId.get(groupChallenge.getChallengeId()))
            .filter(Objects::nonNull)
            .map(this::toWalkedRegion)
            .toList();
        return new WalkedRegionListResult(regions);
    }

    @Transactional(readOnly = true)
    public StepRankingListResult getStepRankings(Long memberId, Long groupId) {
        validateGroupMembership(memberId, groupId);
        GroupChallenge groupChallenge = getDisplayedStepGroupChallenge(groupId);
        Map<Long, Integer> stepCounts = getStepCountsByMember(groupChallenge);
        List<GroupMember> rankedMembers = rankByStepCount(getJoinedGroupMembers(groupId), stepCounts);
        return new StepRankingListResult(IntStream.range(0, rankedMembers.size())
            .mapToObj(index -> toStepRanking(index + 1, rankedMembers.get(index), stepCounts))
            .toList());
    }

    @Transactional
    public StepChallengeChangeResult changeStepChallenge(
        Long memberId,
        Long groupId,
        StepChallengeChangeCommand command
    ) {
        lockGroup(groupId);
        validateGroupMembership(memberId, groupId);
        Challenge challenge = getStepChallenge(command.challengeId());
        StepChallengeDetail detail = getStepChallengeDetail(challenge.getId());
        Optional<GroupChallenge> currentGroupChallenge = findCurrentStepGroupChallenge(groupId);
        return currentGroupChallenge
            .filter(groupChallenge -> groupChallenge.isFor(challenge.getId()))
            .map(groupChallenge -> toChangeResult(groupChallenge, challenge, detail, currentStepCount(groupChallenge)))
            .orElseGet(() -> changeToNewChallenge(groupId, challenge, detail, currentGroupChallenge));
    }

    @Transactional
    public StepRecordUpsertResult upsertDailyStepRecord(
        Long memberId,
        Long groupId,
        StepRecordUpsertCommand command
    ) {
        lockGroup(groupId);
        validateGroupMembership(memberId, groupId);
        GroupChallenge groupChallenge = getCurrentStepGroupChallenge(groupId);
        groupChallenge.validateStepRecordDate(command.recordedOn());

        LocalDateTime now = LocalDateTime.now();
        StepRecord stepRecord = saveDailyStepCount(groupChallenge, memberId, command, now);
        Challenge challenge = getStepChallenge(groupChallenge.getChallengeId());
        StepChallengeDetail detail = getStepChallengeDetail(challenge.getId());
        int currentStepCount = currentStepCount(groupChallenge);
        boolean completed = detail.isReachedBy(currentStepCount);
        if (completed) {
            completeAndStartNext(groupChallenge, detail, now);
        }
        return new StepRecordUpsertResult(
            groupChallenge.getId(),
            stepRecord.getRecordedOn(),
            stepRecord.getStepCount(),
            currentStepCount,
            detail.getTargetStepCount(),
            completed
        );
    }

    /** 같은 날짜를 다시 보내면 합산하지 않고 큰 값을 남긴다. 이 규칙은 upsert 쿼리가 원자적으로 지킨다. */
    private StepRecord saveDailyStepCount(
        GroupChallenge groupChallenge,
        Long memberId,
        StepRecordUpsertCommand command,
        LocalDateTime now
    ) {
        stepRecordRepository.upsertDailyStepCount(
            idGenerator.nextId(),
            groupChallenge.getId(),
            memberId,
            command.recordedOn(),
            command.stepCount(),
            StepSource.API.name(),
            now
        );
        return stepRecordRepository
            .findByGroupChallengeIdAndMemberIdAndRecordedOnAndDeletedAtIsNull(
                groupChallenge.getId(),
                memberId,
                command.recordedOn()
            )
            .orElseThrow(() -> new IllegalStateException("저장한 걸음 수 기록을 찾을 수 없습니다."));
    }

    private void completeAndStartNext(GroupChallenge groupChallenge, StepChallengeDetail detail, LocalDateTime now) {
        groupChallenge.complete(now);
        Optional<StepChallengeDetail> nextDetail = findNextStepChallengeDetail(detail);
        nextDetail.ifPresent(next -> startStepChallenge(
            groupChallenge.getGroupId(),
            next.getChallengeId(),
            now.toLocalDate()
        ));
        notificationRequestService.requestStepChallengeCompleted(
            groupChallenge.getGroupId(),
            groupChallenge.getId(),
            detail.getDestination(),
            nextDetail.map(StepChallengeDetail::getDestination).orElse(null)
        );
    }

    private StepChallengeChangeResult changeToNewChallenge(
        Long groupId,
        Challenge challenge,
        StepChallengeDetail detail,
        Optional<GroupChallenge> currentGroupChallenge
    ) {
        LocalDateTime now = LocalDateTime.now();
        currentGroupChallenge.ifPresent(groupChallenge -> groupChallenge.reset(now));
        GroupChallenge groupChallenge = startStepChallenge(groupId, challenge.getId(), now.toLocalDate());
        return toChangeResult(groupChallenge, challenge, detail, 0);
    }

    private GroupChallenge startStepChallenge(Long groupId, Long challengeId, LocalDate startsOn) {
        return groupChallengeRepository.save(
            GroupChallenge.startStep(idGenerator.nextId(), groupId, challengeId, startsOn)
        );
    }

    private Optional<Challenge> findFirstStepChallenge(List<Challenge> challenges) {
        Map<Long, Challenge> challengesById = challengesById(challenges);
        return stepChallengeDetailRepository.findByChallengeIdInAndDeletedAtIsNull(challengeIds(challenges))
            .stream()
            .min(Comparator.comparingInt(StepChallengeDetail::getDisplayOrder))
            .map(detail -> challengesById.get(detail.getChallengeId()));
    }

    private Optional<StepChallengeDetail> findNextStepChallengeDetail(StepChallengeDetail current) {
        return stepChallengeDetailRepository.findByChallengeIdInAndDeletedAtIsNull(getStepChallengeIds())
            .stream()
            .filter(detail -> detail.comesAfter(current))
            .min(Comparator.comparingInt(StepChallengeDetail::getDisplayOrder));
    }

    private Set<Long> findCompletedChallengeIds(Long groupId, List<Challenge> challenges) {
        return groupChallengeRepository
            .findAllByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
                groupId,
                challengeIds(challenges),
                GroupChallengeStatus.COMPLETED
            )
            .stream()
            .map(GroupChallenge::getChallengeId)
            .collect(Collectors.toSet());
    }

    private List<GroupChallenge> findCompletedStepGroupChallenges(Long groupId, List<Long> stepChallengeIds) {
        return groupChallengeRepository
            .findByGroupIdAndChallengeIdInAndGroupChallengeStatusInAndDeletedAtIsNullOrderByEndedAtAscIdAsc(
                groupId,
                stepChallengeIds,
                List.of(GroupChallengeStatus.COMPLETED)
            );
    }

    private Map<Long, StepChallengeDetail> getStepChallengeDetailsByChallengeId(List<Long> stepChallengeIds) {
        return stepChallengeDetailRepository.findByChallengeIdInAndDeletedAtIsNull(stepChallengeIds)
            .stream()
            .collect(Collectors.toMap(StepChallengeDetail::getChallengeId, Function.identity()));
    }

    private List<StepChallengeOptionResult> toStepChallengeOptions(
        List<Challenge> challenges,
        Long currentChallengeId,
        Set<Long> completedChallengeIds
    ) {
        Map<Long, Challenge> challengesById = challengesById(challenges);
        return stepChallengeDetailRepository.findByChallengeIdInAndDeletedAtIsNull(challengeIds(challenges))
            .stream()
            .sorted(Comparator.comparingInt(StepChallengeDetail::getDisplayOrder))
            .map(detail -> toStepChallengeOption(
                detail,
                challengesById.get(detail.getChallengeId()),
                currentChallengeId,
                completedChallengeIds
            ))
            .toList();
    }

    /** 걸음 수 내림차순, 먼저 들어온 순, 회원 id 순. 동점이어도 같은 순위를 주지 않는다(LLD-0021). */
    private List<GroupMember> rankByStepCount(List<GroupMember> members, Map<Long, Integer> stepCounts) {
        return members.stream()
            .sorted(Comparator
                .comparingInt((GroupMember groupMember) -> stepCounts.getOrDefault(groupMember.getMemberId(), 0))
                .reversed()
                .thenComparing(GroupMember::getJoinedAt)
                .thenComparing(GroupMember::getMemberId))
            .toList();
    }

    private StepChallengeStatusResult toStatusResult(
        GroupChallenge groupChallenge,
        Challenge challenge,
        StepChallengeDetail detail,
        int currentStepCount
    ) {
        return new StepChallengeStatusResult(
            groupChallenge.getId(),
            challenge.getTitle(),
            detail.getTargetStepCount(),
            currentStepCount,
            groupChallenge.getCreatedAt(),
            groupChallenge.getGroupChallengeStatus()
        );
    }

    private StepChallengeChangeResult toChangeResult(
        GroupChallenge groupChallenge,
        Challenge challenge,
        StepChallengeDetail detail,
        int currentStepCount
    ) {
        return new StepChallengeChangeResult(
            groupChallenge.getId(),
            challenge.getId(),
            challenge.getTitle(),
            detail.getTargetStepCount(),
            currentStepCount,
            groupChallenge.getCreatedAt()
        );
    }

    private int currentStepCount(GroupChallenge groupChallenge) {
        return Math.toIntExact(stepRecordRepository.sumStepCountByGroupChallengeId(groupChallenge.getId()));
    }

    private Map<Long, Integer> getStepCountsByMember(GroupChallenge groupChallenge) {
        return stepRecordRepository.sumStepCountByMember(groupChallenge.getId())
            .stream()
            .collect(Collectors.toMap(
                row -> ((Number) row[0]).longValue(),
                row -> Math.toIntExact(((Number) row[1]).longValue())
            ));
    }

    private StepRankingResult toStepRanking(int rank, GroupMember groupMember, Map<Long, Integer> stepCounts) {
        return new StepRankingResult(
            rank,
            groupMember.getMemberId(),
            groupMember.getDisplayNickname(),
            imageUrlResolver.resolve(groupMember.getDisplayProfileImageKey()),
            stepCounts.getOrDefault(groupMember.getMemberId(), 0)
        );
    }

    private WalkedRegionResult toWalkedRegion(StepChallengeDetail detail) {
        return new WalkedRegionResult(detail.getDestination(), detail.regionImageKey());
    }

    private StepChallengeOptionResult toStepChallengeOption(
        StepChallengeDetail detail,
        Challenge challenge,
        Long currentChallengeId,
        Set<Long> completedChallengeIds
    ) {
        if (challenge == null) {
            throw new GeneralException(ErrorStatus.CHALLENGE_NOT_FOUND);
        }
        return new StepChallengeOptionResult(
            challenge.getId(),
            challenge.getTitle(),
            detail.getDeparture(),
            detail.getDestination(),
            detail.getDistanceKm().doubleValue(),
            detail.getTargetStepCount(),
            challenge.getId().equals(currentChallengeId),
            completedChallengeIds.contains(challenge.getId())
        );
    }

    private Map<Long, Challenge> challengesById(List<Challenge> challenges) {
        return challenges.stream()
            .collect(Collectors.toMap(Challenge::getId, Function.identity()));
    }

    private List<Long> challengeIds(List<Challenge> challenges) {
        return challenges.stream()
            .map(Challenge::getId)
            .toList();
    }

    private List<Challenge> getStepChallenges() {
        return challengeRepository.findByChallengeTypeAndDeletedAtIsNull(ChallengeType.STEP);
    }

    private List<Long> getStepChallengeIds() {
        return challengeIds(getStepChallenges());
    }

    private List<GroupMember> getJoinedGroupMembers(Long groupId) {
        return groupMemberRepository
            .findByGroupIdAndGroupMemberStatusAndDeletedAtIsNullOrderByJoinedAtAsc(groupId, GroupMemberStatus.JOINED);
    }

    private GroupChallenge getCurrentStepGroupChallenge(Long groupId) {
        return findCurrentStepGroupChallenge(groupId)
            .orElseThrow(() -> new GeneralException(ErrorStatus.CHALLENGE_IN_PROGRESS_NOT_FOUND));
    }

    /** 진행 중인 챌린지가 없으면 최근 완료한 챌린지를 보여준다. 마지막 챌린지까지 끝낸 그룹이 여기에 해당한다. */
    private GroupChallenge getDisplayedStepGroupChallenge(Long groupId) {
        List<Long> stepChallengeIds = getStepChallengeIds();
        return findCurrentStepGroupChallenge(groupId, stepChallengeIds)
            .or(() -> findLatestCompletedStepGroupChallenge(groupId, stepChallengeIds))
            .orElseThrow(() -> new GeneralException(ErrorStatus.CHALLENGE_IN_PROGRESS_NOT_FOUND));
    }

    private Optional<GroupChallenge> findCurrentStepGroupChallenge(Long groupId) {
        return findCurrentStepGroupChallenge(groupId, getStepChallengeIds());
    }

    private Optional<GroupChallenge> findCurrentStepGroupChallenge(Long groupId, List<Long> stepChallengeIds) {
        if (stepChallengeIds.isEmpty()) {
            return Optional.empty();
        }
        return groupChallengeRepository.findByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
            groupId,
            stepChallengeIds,
            GroupChallengeStatus.IN_PROGRESS
        );
    }

    private Optional<GroupChallenge> findLatestCompletedStepGroupChallenge(Long groupId, List<Long> stepChallengeIds) {
        if (stepChallengeIds.isEmpty()) {
            return Optional.empty();
        }
        return groupChallengeRepository
            .findFirstByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNullOrderByCompletedAtDescIdDesc(
                groupId,
                stepChallengeIds,
                GroupChallengeStatus.COMPLETED
            );
    }

    /**
     * 트랜잭션의 첫 조회여야 한다. 잠금을 얻기 전에 일반 조회를 하면 MySQL REPEATABLE READ 에서
     * 앞선 요청이 커밋한 걸음 수와 챌린지 상태를 보지 못한다. 그룹 존재 여부는 이어지는 검증에서 확인한다.
     */
    private void lockGroup(Long groupId) {
        modyGroupRepository.findByIdForUpdate(groupId);
    }

    private void validateGroupMembership(Long memberId, Long groupId) {
        memberRepository.findById(memberId)
            .filter(Member::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        modyGroupRepository.findById(groupId)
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
    }

    private Challenge getStepChallenge(Long challengeId) {
        return challengeRepository.findByIdAndChallengeTypeAndDeletedAtIsNull(challengeId, ChallengeType.STEP)
            .orElseThrow(() -> new GeneralException(ErrorStatus.CHALLENGE_NOT_FOUND));
    }

    private StepChallengeDetail getStepChallengeDetail(Long challengeId) {
        return stepChallengeDetailRepository.findByChallengeIdAndDeletedAtIsNull(challengeId)
            .orElseThrow(() -> new GeneralException(ErrorStatus.CHALLENGE_NOT_FOUND));
    }
}
