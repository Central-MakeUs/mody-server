package cmc.mody.common.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 원본 이미지 안의 관심 영역. 좌표와 크기는 0~1로 정규화한 값이다. */
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Embeddable
public class ImageCrop {
    @Column(name = "crop_x", precision = 19, scale = 17)
    private BigDecimal x;

    @Column(name = "crop_y", precision = 19, scale = 17)
    private BigDecimal y;

    @Column(name = "crop_width", precision = 19, scale = 17)
    private BigDecimal width;

    @Column(name = "crop_height", precision = 19, scale = 17)
    private BigDecimal height;

    public ImageCrop(BigDecimal x, BigDecimal y, BigDecimal width, BigDecimal height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    /** 네 값이 모두 있어야 앱이 영역을 그릴 수 있다. */
    public boolean isComplete() {
        return x != null && y != null && width != null && height != null;
    }
}
