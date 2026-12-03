package cmc.mody.challenge.domain;

import static org.assertj.core.api.Assertions.assertThat;

import cmc.mody.common.domain.ImageCrop;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ChallengeProofTest {
    private static final LocalDateTime UPLOADED_AT = LocalDateTime.of(2026, 12, 1, 10, 0);

    @Test
    @DisplayName("크롭 영역은 네 값이 모두 있을 때만 있다고 본다.")
    void hasCropRegion() {
        ChallengeProof withCrop = new ChallengeProof(
            1L, 10L, 100L, "proofs/a.jpg",
            new ImageCrop(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ONE),
            UPLOADED_AT
        );
        ChallengeProof partialCrop = new ChallengeProof(
            2L, 10L, 100L, "proofs/b.jpg",
            new ImageCrop(BigDecimal.ZERO, null, BigDecimal.ONE, BigDecimal.ONE),
            UPLOADED_AT
        );
        ChallengeProof withoutCrop = new ChallengeProof(3L, 10L, 100L, "proofs/c.jpg", UPLOADED_AT);

        assertThat(withCrop.hasCropRegion()).isTrue();
        assertThat(partialCrop.hasCropRegion()).isFalse();
        assertThat(withoutCrop.hasCropRegion()).isFalse();
    }

    @Test
    @DisplayName("전역 주간 챌린지의 남은 일수는 마감일까지의 날 수다.")
    void globalRemainingDays() {
        GlobalWeeklyChallenge global = new GlobalWeeklyChallenge(
            1L, 10L, LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 6)
        );

        assertThat(global.remainingDaysFrom(LocalDate.of(2026, 12, 2))).isEqualTo(4);
    }
}
