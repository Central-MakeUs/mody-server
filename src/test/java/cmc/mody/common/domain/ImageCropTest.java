package cmc.mody.common.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ImageCropTest {
    @Test
    @DisplayName("네 값이 모두 있어야 완전한 크롭이다.")
    void isComplete() {
        BigDecimal value = new BigDecimal("0.5");

        assertThat(new ImageCrop(value, value, value, value).isComplete()).isTrue();
        assertThat(new ImageCrop(value, value, value, null).isComplete()).isFalse();
        assertThat(new ImageCrop(null, value, value, value).isComplete()).isFalse();
    }
}
