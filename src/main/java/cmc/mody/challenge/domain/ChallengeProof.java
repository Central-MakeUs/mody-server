package cmc.mody.challenge.domain;

import cmc.mody.common.domain.BaseEntity;
import cmc.mody.common.domain.ImageCrop;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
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

    /** 기존 crop_x, crop_y, crop_width, crop_height 컬럼에 저장한다. 네 값이 모두 없으면 null이다. */
    @Embedded
    private ImageCrop imageCrop;

    @Column(name = "uploaded_at", nullable = false)
    private LocalDateTime uploadedAt;

    public ChallengeProof(Long id, Long groupChallengeId, Long memberId, String imageKey, LocalDateTime uploadedAt) {
        this(id, groupChallengeId, memberId, imageKey, null, uploadedAt);
    }

    public ChallengeProof(
        Long id,
        Long groupChallengeId,
        Long memberId,
        String imageKey,
        ImageCrop imageCrop,
        LocalDateTime uploadedAt
    ) {
        super(id);
        this.groupChallengeId = groupChallengeId;
        this.memberId = memberId;
        this.imageKey = imageKey;
        this.imageCrop = imageCrop;
        this.uploadedAt = uploadedAt;
    }

    /** 크롭 영역은 네 값이 모두 있을 때만 유효하다. */
    public boolean hasCropRegion() {
        return imageCrop != null && imageCrop.isComplete();
    }
}
