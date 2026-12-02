package cmc.mody.challenge.domain;

import cmc.mody.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(
        name = "challenge_proof",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_challenge_proof_group_challenge_member",
                        columnNames = {"group_challenge_id", "member_id"}
                )
        },
        indexes = {
                @Index(name = "idx_challenge_proof_challenge", columnList = "group_challenge_id"),
                @Index(name = "idx_challenge_proof_member", columnList = "member_id")
        }
)
public class ChallengeProof extends BaseEntity {
    @Column(name = "group_challenge_id", nullable = false)
    private Long groupChallengeId;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "image_key", nullable = false, length = 500)
    private String imageKey;

    @Column(name = "crop_x", precision = 19, scale = 17)
    private BigDecimal cropX;

    @Column(name = "crop_y", precision = 19, scale = 17)
    private BigDecimal cropY;

    @Column(name = "crop_width", precision = 19, scale = 17)
    private BigDecimal cropWidth;

    @Column(name = "crop_height", precision = 19, scale = 17)
    private BigDecimal cropHeight;

    @Column(name = "uploaded_at", nullable = false)
    private LocalDateTime uploadedAt;

    public ChallengeProof(Long id, Long groupChallengeId, Long memberId, String imageKey, LocalDateTime uploadedAt) {
        this(id, groupChallengeId, memberId, imageKey, null, null, null, null, uploadedAt);
    }

    public ChallengeProof(
        Long id,
        Long groupChallengeId,
        Long memberId,
        String imageKey,
        BigDecimal cropX,
        BigDecimal cropY,
        BigDecimal cropWidth,
        BigDecimal cropHeight,
        LocalDateTime uploadedAt
    ) {
        super(id);
        this.groupChallengeId = groupChallengeId;
        this.memberId = memberId;
        this.imageKey = imageKey;
        this.cropX = cropX;
        this.cropY = cropY;
        this.cropWidth = cropWidth;
        this.cropHeight = cropHeight;
        this.uploadedAt = uploadedAt;
    }

    /** 크롭 영역은 네 값이 모두 있을 때만 유효하다. */
    public boolean hasCropRegion() {
        return cropX != null && cropY != null && cropWidth != null && cropHeight != null;
    }
}
