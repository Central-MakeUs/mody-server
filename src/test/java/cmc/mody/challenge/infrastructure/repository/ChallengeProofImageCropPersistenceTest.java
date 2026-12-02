package cmc.mody.challenge.infrastructure.repository;

import static org.assertj.core.api.Assertions.assertThat;

import cmc.mody.challenge.domain.ChallengeProof;
import cmc.mody.common.domain.ImageCrop;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

/** 인증 사진의 크롭 값 객체는 기존 crop_* 컬럼 그대로 저장되고, 값이 없으면 null로 읽힌다. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ChallengeProofImageCropPersistenceTest {
    private static final LocalDateTime AT = LocalDateTime.of(2026, 12, 1, 12, 0);

    @Autowired
    private TestEntityManager entityManager;

    @Test
    @DisplayName("크롭 값을 저장하고 다시 읽는다.")
    void persistImageCrop() {
        ImageCrop crop = new ImageCrop(
            new BigDecimal("0.22985781990521326"),
            new BigDecimal("0.3815165876777251"),
            new BigDecimal("0.5402843601895736"),
            new BigDecimal("0.23696682464454974")
        );
        entityManager.persist(new ChallengeProof(1L, 10L, 100L, "proofs/1.jpg", crop, AT));
        entityManager.flush();
        entityManager.clear();

        ChallengeProof found = entityManager.find(ChallengeProof.class, 1L);

        assertThat(found.hasCropRegion()).isTrue();
        assertThat(found.getImageCrop().getX()).isEqualByComparingTo("0.22985781990521326");
        assertThat(found.getImageCrop().getY()).isEqualByComparingTo("0.3815165876777251");
        assertThat(found.getImageCrop().getWidth()).isEqualByComparingTo("0.5402843601895736");
        assertThat(found.getImageCrop().getHeight()).isEqualByComparingTo("0.23696682464454974");
    }

    @Test
    @DisplayName("크롭 없이 저장하면 null로 읽힌다.")
    void persistWithoutImageCrop() {
        entityManager.persist(new ChallengeProof(2L, 10L, 101L, "proofs/2.jpg", AT));
        entityManager.flush();
        entityManager.clear();

        ChallengeProof found = entityManager.find(ChallengeProof.class, 2L);

        assertThat(found.getImageCrop()).isNull();
        assertThat(found.hasCropRegion()).isFalse();
    }
}
