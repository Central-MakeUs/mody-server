package cmc.mody.challenge.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GroupChallengeTest {
    private static final LocalDate STARTS_ON = LocalDate.of(2026, 11, 30);
    private static final LocalDate ENDS_ON = LocalDate.of(2026, 12, 6);

    @Test
    @DisplayName("걸음수 챌린지는 끝나는 날 없이 진행 중으로 시작한다.")
    void startStep() {
        GroupChallenge groupChallenge = GroupChallenge.startStep(1L, 10L, 100L, STARTS_ON);

        assertThat(groupChallenge.isInProgress()).isTrue();
        assertThat(groupChallenge.getStartsOn()).isEqualTo(STARTS_ON);
        assertThat(groupChallenge.getEndsOn()).isEqualTo(LocalDate.of(9999, 12, 31));
        assertThat(groupChallenge.isFor(100L)).isTrue();
        assertThat(groupChallenge.isFor(101L)).isFalse();
    }

    @Test
    @DisplayName("전역 주간 챌린지 사본은 원본 기간과 원본 id를 가진다.")
    void linkToGlobal() {
        GlobalWeeklyChallenge global = new GlobalWeeklyChallenge(7L, 70L, STARTS_ON, ENDS_ON);

        GroupChallenge copy = GroupChallenge.linkToGlobal(1L, 10L, 100L, global);

        assertThat(copy.getGlobalWeeklyChallengeId()).isEqualTo(7L);
        assertThat(copy.getChallengeId()).isEqualTo(100L);
        assertThat(copy.getStartsOn()).isEqualTo(STARTS_ON);
        assertThat(copy.getEndsOn()).isEqualTo(ENDS_ON);
    }

    @Test
    @DisplayName("걸음 수는 챌린지 시작일 이전 날짜로 저장할 수 없다.")
    void validateStepRecordDate() {
        GroupChallenge groupChallenge = GroupChallenge.startStep(1L, 10L, 100L, STARTS_ON);

        assertThatCode(() -> groupChallenge.validateStepRecordDate(STARTS_ON)).doesNotThrowAnyException();
        assertStatus(
            () -> groupChallenge.validateStepRecordDate(STARTS_ON.minusDays(1)),
            ErrorStatus.CHALLENGE_VALIDATION_FAILED
        );
    }

    @Test
    @DisplayName("주간 챌린지 인증은 진행 중이고 기간 안일 때만 받는다.")
    void validateProofAcceptableOn() {
        GroupChallenge groupChallenge = weekly();

        assertThatCode(() -> groupChallenge.validateProofAcceptableOn(STARTS_ON)).doesNotThrowAnyException();
        assertThatCode(() -> groupChallenge.validateProofAcceptableOn(ENDS_ON)).doesNotThrowAnyException();
        assertStatus(
            () -> groupChallenge.validateProofAcceptableOn(STARTS_ON.minusDays(1)),
            ErrorStatus.CHALLENGE_VALIDATION_FAILED
        );
        assertStatus(
            () -> groupChallenge.validateProofAcceptableOn(ENDS_ON.plusDays(1)),
            ErrorStatus.CHALLENGE_VALIDATION_FAILED
        );
    }

    @Test
    @DisplayName("완료한 주간 챌린지에 인증하면 완료 오류를, 변경 종료된 챌린지는 입력값 오류를 낸다.")
    void validateProofAcceptableOnClosedChallenge() {
        GroupChallenge completed = weekly();
        completed.complete(LocalDateTime.of(2026, 12, 1, 10, 0));
        GroupChallenge reset = weekly();
        reset.reset(LocalDateTime.of(2026, 12, 1, 10, 0));

        assertStatus(() -> completed.validateProofAcceptableOn(STARTS_ON), ErrorStatus.CHALLENGE_ALREADY_COMPLETED);
        assertStatus(() -> reset.validateProofAcceptableOn(STARTS_ON), ErrorStatus.CHALLENGE_VALIDATION_FAILED);
    }

    @Test
    @DisplayName("완료한 챌린지만 공유할 수 있다.")
    void validateShareable() {
        GroupChallenge groupChallenge = weekly();
        assertStatus(groupChallenge::validateShareable, ErrorStatus.CHALLENGE_NOT_COMPLETED);

        groupChallenge.complete(LocalDateTime.of(2026, 12, 1, 10, 0));

        assertThatCode(groupChallenge::validateShareable).doesNotThrowAnyException();
        assertThat(groupChallenge.isCompleted()).isTrue();
    }

    @Test
    @DisplayName("남은 일수는 마감일까지의 날 수다.")
    void remainingDaysFrom() {
        GroupChallenge groupChallenge = weekly();

        assertThat(groupChallenge.remainingDaysFrom(STARTS_ON)).isEqualTo(6);
        assertThat(groupChallenge.remainingDaysFrom(ENDS_ON)).isZero();
        assertThat(groupChallenge.isOpenOn(ENDS_ON.plusDays(1))).isFalse();
    }

    private GroupChallenge weekly() {
        return new GroupChallenge(1L, 10L, 100L, STARTS_ON, ENDS_ON);
    }

    private void assertStatus(org.assertj.core.api.ThrowableAssert.ThrowingCallable callable, ErrorStatus status) {
        assertThatThrownBy(callable)
            .isInstanceOfSatisfying(GeneralException.class, exception ->
                assertThat(exception.getStatus()).isEqualTo(status));
    }
}
