package cmc.mody.challenge.application;

import cmc.mody.challenge.application.dto.GlobalWeeklyChallengeCommand;
import cmc.mody.challenge.application.dto.GlobalWeeklyChallengeCreateResult;
import cmc.mody.challenge.application.dto.GlobalWeeklyChallengeListResult;
import cmc.mody.challenge.application.dto.GlobalWeeklyChallengeResult;
import cmc.mody.challenge.application.dto.GlobalWeeklyChallengeSyncResult;
import cmc.mody.challenge.domain.Challenge;
import cmc.mody.challenge.domain.ChallengeType;
import cmc.mody.challenge.domain.GlobalWeeklyChallenge;
import cmc.mody.challenge.domain.GroupChallenge;
import cmc.mody.challenge.infrastructure.repository.ChallengeRepository;
import cmc.mody.challenge.infrastructure.repository.GlobalWeeklyChallengeRepository;
import cmc.mody.challenge.infrastructure.repository.GroupChallengeRepository;
import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.id.IdGenerator;
import cmc.mody.grouping.domain.ModyGroup;
import cmc.mody.grouping.infrastructure.repository.ModyGroupRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GlobalWeeklyChallengeService {
    private final IdGenerator idGenerator;
    private final ChallengeRepository challengeRepository;
    private final GlobalWeeklyChallengeRepository globalWeeklyChallengeRepository;
    private final GroupChallengeRepository groupChallengeRepository;
    private final ModyGroupRepository modyGroupRepository;

    @Transactional
    public GlobalWeeklyChallengeCreateResult create(GlobalWeeklyChallengeCommand command) {
        return create(null, command);
    }

    @Transactional
    public GlobalWeeklyChallengeCreateResult create(String idempotencyKey, GlobalWeeklyChallengeCommand command) {
        String normalizedIdempotencyKey = normalizeIdempotencyKey(idempotencyKey);
        Optional<GlobalWeeklyChallenge> existing = findByIdempotencyKey(normalizedIdempotencyKey);
        if (existing.isPresent()) {
            return toCreateResult(existing.get());
        }

        Challenge sourceChallenge = saveWeeklyChallenge(command.title(), command.description());
        GlobalWeeklyChallenge globalWeeklyChallenge = globalWeeklyChallengeRepository.save(new GlobalWeeklyChallenge(
            idGenerator.nextId(),
            sourceChallenge.getId(),
            normalizedIdempotencyKey,
            command.startsOn(),
            command.endsOn()
        ));
        int linkedGroupCount = linkToActiveGroups(globalWeeklyChallenge, sourceChallenge);
        return GlobalWeeklyChallengeCreateResult.from(globalWeeklyChallenge, sourceChallenge, linkedGroupCount);
    }

    @Transactional
    public GlobalWeeklyChallengeSyncResult syncGroups(Long globalWeeklyChallengeId) {
        GlobalWeeklyChallenge globalWeeklyChallenge = getActiveGlobalWeeklyChallenge(globalWeeklyChallengeId);
        Challenge sourceChallenge = getWeeklyChallenge(globalWeeklyChallenge.getChallengeId());
        int linkedGroupCount = linkToActiveGroups(globalWeeklyChallenge, sourceChallenge, true);
        return new GlobalWeeklyChallengeSyncResult(globalWeeklyChallengeId, linkedGroupCount);
    }

    @Transactional(readOnly = true)
    public GlobalWeeklyChallengeListResult getAll() {
        List<GlobalWeeklyChallengeResult> challenges = globalWeeklyChallengeRepository
            .findByDeletedAtIsNullOrderByStartsOnDescIdDesc()
            .stream()
            .filter(GlobalWeeklyChallenge::isActive)
            .map(this::toResult)
            .toList();
        return new GlobalWeeklyChallengeListResult(challenges);
    }

    @Transactional
    public GlobalWeeklyChallengeResult update(Long globalWeeklyChallengeId, GlobalWeeklyChallengeCommand command) {
        GlobalWeeklyChallenge globalWeeklyChallenge = getActiveGlobalWeeklyChallenge(globalWeeklyChallengeId);
        Challenge sourceChallenge = getWeeklyChallenge(globalWeeklyChallenge.getChallengeId());
        sourceChallenge.update(command.title(), command.description());
        globalWeeklyChallenge.updatePeriod(command.startsOn(), command.endsOn());
        updateGroupCopies(globalWeeklyChallengeId, command);
        return toResult(globalWeeklyChallenge);
    }

    @Transactional
    public void delete(Long globalWeeklyChallengeId) {
        GlobalWeeklyChallenge globalWeeklyChallenge = getActiveGlobalWeeklyChallenge(globalWeeklyChallengeId);
        Challenge sourceChallenge = getWeeklyChallenge(globalWeeklyChallenge.getChallengeId());
        globalWeeklyChallenge.delete();
        sourceChallenge.delete();
        groupChallengeRepository.findByGlobalWeeklyChallengeIdAndDeletedAtIsNull(globalWeeklyChallengeId)
            .stream()
            .map(GroupChallenge::getChallengeId)
            .filter(challengeId -> !challengeId.equals(sourceChallenge.getId()))
            .distinct()
            .map(this::getWeeklyChallengeIncludingInactive)
            .forEach(Challenge::delete);
    }

    /** 진행 중인 원본과 아직 시작하지 않은 원본을 모두 연결한다. 원본은 등록 시점의 그룹에만 연결되기 때문이다. */
    @Transactional
    public void initializeForNewGroup(Long groupId) {
        LocalDate today = LocalDate.now();
        globalWeeklyChallengeRepository
            .findByEndsOnGreaterThanEqualAndDeletedAtIsNull(today)
            .stream()
            .filter(GlobalWeeklyChallenge::isActive)
            .filter(globalWeeklyChallenge -> !isLinked(groupId, globalWeeklyChallenge.getId()))
            .forEach(globalWeeklyChallenge -> groupChallengeRepository.save(toGroupCopy(
                groupId,
                globalWeeklyChallenge,
                getWeeklyChallenge(globalWeeklyChallenge.getChallengeId())
            )));
    }

    private int linkToActiveGroups(GlobalWeeklyChallenge globalWeeklyChallenge, Challenge sourceChallenge) {
        return linkToActiveGroups(globalWeeklyChallenge, sourceChallenge, false);
    }

    private int linkToActiveGroups(
        GlobalWeeklyChallenge globalWeeklyChallenge,
        Challenge sourceChallenge,
        boolean skipAlreadyLinkedGroups
    ) {
        List<ModyGroup> groups = modyGroupRepository.findByDeletedAtIsNullOrderByCreatedAtDesc()
            .stream()
            .filter(ModyGroup::isActive)
            .filter(group -> !skipAlreadyLinkedGroups || !isLinked(group.getId(), globalWeeklyChallenge.getId()))
            .toList();
        List<GroupChallenge> groupChallenges = groups.stream()
            .map(group -> toGroupCopy(group.getId(), globalWeeklyChallenge, sourceChallenge))
            .toList();
        groupChallengeRepository.saveAll(groupChallenges);
        return groupChallenges.size();
    }

    /** 그룹마다 원본 challenge를 복사한 사본을 만들어 연결한다. 그룹별 challengeId 고유성을 지키기 위해서다. */
    private GroupChallenge toGroupCopy(Long groupId, GlobalWeeklyChallenge globalWeeklyChallenge, Challenge source) {
        Challenge copy = saveWeeklyChallenge(source.getTitle(), source.getDescription());
        return GroupChallenge.linkToGlobal(idGenerator.nextId(), groupId, copy.getId(), globalWeeklyChallenge);
    }

    private void updateGroupCopies(Long globalWeeklyChallengeId, GlobalWeeklyChallengeCommand command) {
        List<GroupChallenge> groupChallenges = groupChallengeRepository
            .findByGlobalWeeklyChallengeIdAndDeletedAtIsNull(globalWeeklyChallengeId);
        Map<Long, Challenge> copiesById = challengeRepository.findAllById(
                groupChallenges.stream().map(GroupChallenge::getChallengeId).distinct().toList()
            ).stream()
            .collect(Collectors.toMap(Challenge::getId, Function.identity()));
        groupChallenges.forEach(groupChallenge -> {
            Challenge copy = copiesById.get(groupChallenge.getChallengeId());
            if (copy != null) {
                copy.update(command.title(), command.description());
            }
            groupChallenge.updatePeriod(command.startsOn(), command.endsOn());
        });
    }

    private boolean isLinked(Long groupId, Long globalWeeklyChallengeId) {
        return groupChallengeRepository.existsByGroupIdAndGlobalWeeklyChallengeIdAndDeletedAtIsNull(
            groupId,
            globalWeeklyChallengeId
        );
    }

    private long countLinkedGroups(GlobalWeeklyChallenge globalWeeklyChallenge) {
        return groupChallengeRepository.countByGlobalWeeklyChallengeIdAndDeletedAtIsNull(globalWeeklyChallenge.getId());
    }

    private Optional<GlobalWeeklyChallenge> findByIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null) {
            return Optional.empty();
        }
        return globalWeeklyChallengeRepository.findByIdempotencyKeyAndDeletedAtIsNull(idempotencyKey);
    }

    private GlobalWeeklyChallengeResult toResult(GlobalWeeklyChallenge globalWeeklyChallenge) {
        Challenge challenge = getWeeklyChallenge(globalWeeklyChallenge.getChallengeId());
        long linkedGroupCount = countLinkedGroups(globalWeeklyChallenge);
        return GlobalWeeklyChallengeResult.from(globalWeeklyChallenge, challenge, linkedGroupCount);
    }

    private GlobalWeeklyChallengeCreateResult toCreateResult(GlobalWeeklyChallenge globalWeeklyChallenge) {
        Challenge challenge = getWeeklyChallenge(globalWeeklyChallenge.getChallengeId());
        return GlobalWeeklyChallengeCreateResult.from(
            globalWeeklyChallenge,
            challenge,
            (int) countLinkedGroups(globalWeeklyChallenge)
        );
    }

    private GlobalWeeklyChallenge getActiveGlobalWeeklyChallenge(Long globalWeeklyChallengeId) {
        return globalWeeklyChallengeRepository.findByIdAndDeletedAtIsNull(globalWeeklyChallengeId)
            .filter(GlobalWeeklyChallenge::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.CHALLENGE_NOT_FOUND));
    }

    private Challenge getWeeklyChallenge(Long challengeId) {
        return challengeRepository.findByIdAndChallengeTypeAndDeletedAtIsNull(challengeId, ChallengeType.PHOTO)
            .filter(Challenge::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.CHALLENGE_NOT_FOUND));
    }

    private Challenge getWeeklyChallengeIncludingInactive(Long challengeId) {
        return challengeRepository.findByIdAndChallengeTypeAndDeletedAtIsNull(challengeId, ChallengeType.PHOTO)
            .orElseThrow(() -> new GeneralException(ErrorStatus.CHALLENGE_NOT_FOUND));
    }

    private Challenge saveWeeklyChallenge(String title, String description) {
        return challengeRepository.save(new Challenge(idGenerator.nextId(), ChallengeType.PHOTO, title, description));
    }

    private String normalizeIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return null;
        }
        if (idempotencyKey.length() > 100) {
            throw new GeneralException(ErrorStatus.CHALLENGE_VALIDATION_FAILED);
        }
        return idempotencyKey;
    }
}
