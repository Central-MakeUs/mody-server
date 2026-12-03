package cmc.mody.auth.domain;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "refresh_token")
public class RefreshToken extends BaseEntity {
    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(nullable = false, length = 500)
    private String token;

    public RefreshToken(Long id, Long memberId, String token) {
        super(id);
        this.memberId = memberId;
        this.token = token;
    }

    public boolean isOwnedBy(Long memberId) {
        return this.memberId.equals(memberId);
    }

    /** 다른 회원의 토큰이면 저장된 토큰이 없는 것과 같은 코드로 거절한다. */
    public void validateOwnedBy(Long memberId) {
        if (!isOwnedBy(memberId)) {
            throw new GeneralException(ErrorStatus.INVALID_REFRESH_TOKEN);
        }
    }
}
