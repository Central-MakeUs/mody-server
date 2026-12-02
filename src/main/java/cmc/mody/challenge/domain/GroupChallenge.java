package cmc.mody.challenge.domain;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(
        name = "group_challenge",
        indexes = {
                @Index(name = "idx_group_challenge_group_period", columnList = "group_id, starts_on, ends_on")
        }
)
public class GroupChallenge extends BaseEntity {
    private static final LocalDate OPEN_ENDED_DATE = LocalDate.of(9999, 12, 31);

    @Column(name = "group_id", nullable = false)
    private Long groupId;

    @Column(name = "challenge_id", nullable = false)
    private Long challengeId;

    @Column(name = "global_weekly_challenge_id")
    private Long globalWeeklyChallengeId;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GroupChallengeStatus groupChallengeStatus = GroupChallengeStatus.IN_PROGRESS;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    public GroupChallenge(Long id, Long groupId, Long challengeId, LocalDate startsOn, LocalDate endsOn) {
        this(id, groupId, challengeId, null, startsOn, endsOn);
    }

    public GroupChallenge(
        Long id,
        Long groupId,
        Long challengeId,
        Long globalWeeklyChallengeId,
        LocalDate startsOn,
        LocalDate endsOn
    ) {
        super(id);
        this.groupId = groupId;
        this.challengeId = challengeId;
        this.globalWeeklyChallengeId = globalWeeklyChallengeId;
        this.startsOn = startsOn;
        this.endsOn = endsOn;
    }

    /** 전역 주간 챌린지 원본의 기간을 그대로 가진 그룹 사본이다. */
    public static GroupChallenge linkToGlobal(
        Long id,
        Long groupId,
        Long challengeId,
        GlobalWeeklyChallenge globalWeeklyChallenge
    ) {
        return new GroupChallenge(
            id,
            groupId,
            challengeId,
            globalWeeklyChallenge.getId(),
            globalWeeklyChallenge.getStartsOn(),
            globalWeeklyChallenge.getEndsOn()
        );
    }

    /** 걸음수 챌린지는 끝나는 날이 없다. 목표를 채우거나 다른 챌린지로 바꿀 때 끝난다. */
    public static GroupChallenge startStep(Long id, Long groupId, Long challengeId, LocalDate startsOn) {
        return new GroupChallenge(id, groupId, challengeId, startsOn, OPEN_ENDED_DATE);
    }

    public boolean isInProgress() {
        return groupChallengeStatus == GroupChallengeStatus.IN_PROGRESS;
    }

    public boolean isCompleted() {
        return groupChallengeStatus == GroupChallengeStatus.COMPLETED;
    }

    public boolean isFor(Long challengeId) {
        return this.challengeId.equals(challengeId);
    }

    public boolean isOpenOn(LocalDate date) {
        return !date.isBefore(startsOn) && !date.isAfter(endsOn);
    }

    public int remainingDaysFrom(LocalDate today) {
        return Math.toIntExact(ChronoUnit.DAYS.between(today, endsOn));
    }

    /** 걸음 수는 챌린지 시작일 이후 날짜로만 쌓인다. */
    public void validateStepRecordDate(LocalDate recordedOn) {
        if (recordedOn.isBefore(startsOn)) {
            throw new GeneralException(ErrorStatus.CHALLENGE_VALIDATION_FAILED);
        }
    }

    /** 주간 챌린지 인증은 진행 중이고 기간 안일 때만 받는다. 이미 완료했으면 완료 오류를 먼저 알린다. */
    public void validateProofAcceptableOn(LocalDate today) {
        if (isCompleted()) {
            throw new GeneralException(ErrorStatus.CHALLENGE_ALREADY_COMPLETED);
        }
        if (!isInProgress() || !isOpenOn(today)) {
            throw new GeneralException(ErrorStatus.CHALLENGE_VALIDATION_FAILED);
        }
    }

    public void validateShareable() {
        if (!isCompleted()) {
            throw new GeneralException(ErrorStatus.CHALLENGE_NOT_COMPLETED);
        }
    }

    public void reset(LocalDateTime endedAt) {
        this.groupChallengeStatus = GroupChallengeStatus.RESET;
        this.endedAt = endedAt;
    }

    public void complete(LocalDateTime completedAt) {
        this.groupChallengeStatus = GroupChallengeStatus.COMPLETED;
        this.completedAt = completedAt;
        this.endedAt = completedAt;
    }

    public void updatePeriod(LocalDate startsOn, LocalDate endsOn) {
        this.startsOn = startsOn;
        this.endsOn = endsOn;
    }

    public DayOfWeek getDueDayOfWeek() {
        return endsOn.getDayOfWeek();
    }
}
